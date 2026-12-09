package uz.klinika.changerequest;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import uz.klinika.audit.AuditAction;
import uz.klinika.audit.AuditService;
import uz.klinika.common.BadRequestException;
import uz.klinika.common.ConflictException;
import uz.klinika.common.I18n;
import uz.klinika.common.NotFoundException;
import uz.klinika.doctor.Doctor;
import uz.klinika.doctor.DoctorRepository;
import uz.klinika.notification.Notices;
import uz.klinika.schedule.ScheduleRequest;
import uz.klinika.schedule.ScheduleService;
import uz.klinika.schedule.WorkingHoursDto;
import uz.klinika.timeoff.TimeOffRequest;
import uz.klinika.timeoff.TimeOffService;
import uz.klinika.user.User;
import uz.klinika.user.UserRepository;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Shifokor ish jadvali va ta'tilni o'zi o'zgartira olmaydi: so'rov yuboradi, admin tasdiqlaydi yoki rad etadi.
 * Tasdiqlanganda o'zgarish admin nomidan, odatdagi qoidalar bilan qo'llanadi.
 */
@Service
@RequiredArgsConstructor
public class ChangeRequestService {

    private final ChangeRequestRepository repository;
    private final uz.klinika.telegram.StaffAlerts staffAlerts;
    private final DoctorRepository doctorRepository;
    private final UserRepository userRepository;
    private final ScheduleService scheduleService;
    private final TimeOffService timeOffService;
    private final AuditService auditService;
    private final ApplicationEventPublisher events;
    private final ObjectMapper objectMapper;
    private final Clock clock;

    // ---------- Shifokor ----------

    @Transactional
    public ChangeRequestDtos.Response submitSchedule(Long userId, ScheduleRequest req) {
        Doctor doctor = doctorByUser(userId);
        scheduleService.check(doctor.getId(), req);
        // Oldingi kutilayotgan jadval so'rovi yangisi bilan almashadi
        repository.findPending(doctor.getId(), RequestType.SCHEDULE).forEach(r -> r.setStatus(RequestStatus.CANCELLED));
        ChangeRequest r = new ChangeRequest();
        r.setDoctor(doctor);
        r.setType(RequestType.SCHEDULE);
        try {
            r.setDaysJson(objectMapper.writeValueAsString(req.days()));
        } catch (JsonProcessingException e) {
            throw new BadRequestException("Jadvalni o'qib bo'lmadi");
        }
        return finishOrAutoApprove(doctor, repository.save(r));
    }

    /**
     * Demo shifokor so'rovi haqiqiy admin oldiga bormaydi: u darhol avtomatik tasdiqlanadi (demo dunyoda
     * jarayon oxirigacha ko'rinsin). Haqiqiy shifokor so'rovi admin qaroriga qoladi.
     */
    private ChangeRequestDtos.Response finishOrAutoApprove(Doctor doctor, ChangeRequest saved) {
        if (doctor.getUser().isDemo()) {
            return approve(null, saved.getId(), new ChangeRequestDtos.Decision(false, "Demo: avtomatik tasdiqlandi"));
        }
        String name = doctor.getUser().getFullName();
        staffAlerts.admins("📝 " + name + " yangi so'rov yubordi. Saytda: So'rovlar bo'limi.",
                "📝 " + name + " отправил(а) новый запрос. На сайте: раздел «Запросы».",
                "📝 " + name + " sent a new request. See the Requests page.");
        return toResponse(saved);
    }

    @Transactional
    public ChangeRequestDtos.Response submitTimeOff(Long userId, TimeOffRequest req) {
        Doctor doctor = doctorByUser(userId);
        timeOffService.validateRange(req);
        ChangeRequest r = new ChangeRequest();
        r.setDoctor(doctor);
        r.setType(RequestType.TIME_OFF);
        r.setStartDate(req.startDate());
        r.setEndDate(req.endDate());
        r.setReason(blankToNull(req.reason()));
        return finishOrAutoApprove(doctor, repository.save(r));
    }

    @Transactional(readOnly = true)
    public List<ChangeRequestDtos.Response> mine(Long userId) {
        Doctor doctor = doctorByUser(userId);
        return repository.findByDoctor(doctor.getId(), PageRequest.of(0, 30)).stream().map(this::toResponse).toList();
    }

    @Transactional
    public void cancel(Long userId, Long id) {
        Doctor doctor = doctorByUser(userId);
        ChangeRequest r = repository.findById(id).filter(x -> x.getDoctor().getId().equals(doctor.getId()))
                .orElseThrow(() -> new NotFoundException("So'rov topilmadi"));
        if (r.getStatus() != RequestStatus.PENDING) {
            throw new ConflictException("Faqat kutilayotgan so'rovni bekor qilish mumkin");
        }
        r.setStatus(RequestStatus.CANCELLED);
    }

    // ---------- Admin ----------

    @Transactional(readOnly = true)
    public List<ChangeRequestDtos.Response> list(RequestStatus status) {
        return repository.findByStatus(status, PageRequest.of(0, 100)).stream().map(this::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public ChangeRequestDtos.Count pendingCount() {
        return new ChangeRequestDtos.Count(repository.countRealByStatus(RequestStatus.PENDING));
    }

    @Transactional
    public ChangeRequestDtos.Response approve(Long adminId, Long id, ChangeRequestDtos.Decision decision) {
        ChangeRequest r = pending(id);
        String what;
        if (r.getType() == RequestType.SCHEDULE) {
            scheduleService.replaceForDoctor(r.getDoctor().getId(), new ScheduleRequest(readDays(r)));
            auditService.log(AuditAction.SCHEDULE_CHANGED, "doctor", r.getDoctor().getId(), "so'rov #" + r.getId());
            what = "Ish jadvali";
        } else {
            timeOffService.createForDoctor(r.getDoctor().getId(),
                    new TimeOffRequest(r.getStartDate(), r.getEndDate(), r.getReason(), decision.cancelExisting()));
            auditService.log(AuditAction.TIME_OFF_ADDED, "doctor", r.getDoctor().getId(),
                    r.getStartDate() + " - " + r.getEndDate());
            what = "Ta'til " + r.getStartDate() + " – " + r.getEndDate();
        }
        decide(r, adminId, RequestStatus.APPROVED, decision.note());
        String l = r.getDoctor().getUser().getLang();
        auditService.log(AuditAction.CHANGE_REQUEST_APPROVED, "change_request", r.getId(), what);
        events.publishEvent(Notices.requestDecision(r.getDoctor().getUser(), requestName(r, l), true, decision.note()));
        return toResponse(r);
    }

    @Transactional
    public ChangeRequestDtos.Response reject(Long adminId, Long id, ChangeRequestDtos.Rejection rejection) {
        ChangeRequest r = pending(id);
        decide(r, adminId, RequestStatus.REJECTED, rejection.note());
        String what = r.getType() == RequestType.SCHEDULE ? "Ish jadvali"
                : "Ta'til " + r.getStartDate() + " – " + r.getEndDate();
        auditService.log(AuditAction.CHANGE_REQUEST_REJECTED, "change_request", r.getId(), what);
        events.publishEvent(Notices.requestDecision(r.getDoctor().getUser(), requestName(r, r.getDoctor().getUser().getLang()),
                false, rejection.note()));
        return toResponse(r);
    }

    // ---------- yordamchi ----------

    private ChangeRequest pending(Long id) {
        ChangeRequest r = repository.findWithDoctorById(id).orElseThrow(() -> new NotFoundException("So'rov topilmadi"));
        if (r.getStatus() != RequestStatus.PENDING) {
            throw new ConflictException("Bu so'rov allaqachon ko'rib chiqilgan");
        }
        return r;
    }

    /** adminId == null: tizim o'zi hal qildi (demo so'rovi). */
    private void decide(ChangeRequest r, Long adminId, RequestStatus status, String note) {
        String by = adminId == null ? "Avtomatik (demo)"
                : userRepository.findById(adminId).orElseThrow(() -> new NotFoundException("Foydalanuvchi topilmadi")).getFullName();
        r.setStatus(status);
        r.setDecidedBy(adminId);
        r.setDecidedByName(by);
        r.setDecidedAt(LocalDateTime.now(clock));
        r.setDecisionNote(blankToNull(note));
    }

    private List<WorkingHoursDto> readDays(ChangeRequest r) {
        try {
            return objectMapper.readValue(r.getDaysJson(), new TypeReference<List<WorkingHoursDto>>() {
            });
        } catch (JsonProcessingException e) {
            throw new BadRequestException("So'rovdagi jadval buzilgan");
        }
    }

    private ChangeRequestDtos.Response toResponse(ChangeRequest r) {
        boolean schedule = r.getType() == RequestType.SCHEDULE;
        boolean open = r.getStatus() == RequestStatus.PENDING;
        int affected = !schedule && open ? timeOffService.countAffected(r.getDoctor().getId(), r.getStartDate(), r.getEndDate()) : 0;
        return new ChangeRequestDtos.Response(r.getId(), r.getDoctor().getId(), r.getDoctor().getUser().getFullName(),
                r.getType(), r.getStatus(), schedule ? readDays(r) : null,
                schedule && open ? scheduleService.getForDoctor(r.getDoctor().getId()) : null,
                r.getStartDate(), r.getEndDate(), r.getReason(), affected, r.getDecidedByName(), r.getDecidedAt(),
                r.getDecisionNote(), r.getCreatedAt());
    }

    private Doctor doctorByUser(Long userId) {
        return doctorRepository.findByUserId(userId)
                .orElseThrow(() -> new NotFoundException("Shifokor profili topilmadi"));
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }

    /** Bildirishnoma uchun so'rov nomi shifokor tilida. */
    private static String requestName(ChangeRequest r, String lang) {
        if (r.getType() == RequestType.SCHEDULE) {
            return I18n.pick(lang, "Ish jadvali", "График работы", "Work schedule");
        }
        String range = r.getStartDate() + " – " + r.getEndDate();
        return I18n.pick(lang, "Ta'til ", "Отпуск ", "Leave ") + range;
    }
}
