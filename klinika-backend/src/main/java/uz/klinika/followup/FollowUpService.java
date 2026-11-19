package uz.klinika.followup;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import uz.klinika.appointment.Appointment;
import uz.klinika.appointment.AppointmentRepository;
import uz.klinika.appointment.AppointmentStatus;
import uz.klinika.audit.AuditAction;
import uz.klinika.audit.AuditService;
import uz.klinika.common.BadRequestException;
import uz.klinika.common.NotFoundException;
import uz.klinika.doctor.Doctor;
import uz.klinika.doctor.DoctorRepository;
import uz.klinika.notification.Notices;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Qayta qabul: shifokor "2 haftadan keyin keling" deb sana belgilaydi. Sanaga 2 kun qolganda (yoki o'tgan bo'lsa,
 * keyingi ertalab) bemorga email/Telegram eslatma ketadi. Bemor shu shifokorga allaqachon yozilgan bo'lsa,
 * eslatma yuborilmaydi va ro'yxatda ham ko'rinmaydi.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class FollowUpService {

    static final int REMIND_DAYS_BEFORE = 2;
    static final int STOP_AFTER_DAYS = 14;

    private final FollowUpRepository followUpRepository;
    private final AppointmentRepository appointmentRepository;
    private final DoctorRepository doctorRepository;
    private final AuditService auditService;
    private final ApplicationEventPublisher events;
    private final Clock clock;

    @Transactional
    public FollowUpResponse set(Long doctorUserId, Long appointmentId, FollowUpRequest req) {
        Doctor doctor = doctorByUser(doctorUserId);
        Appointment a = appointmentRepository.findWithDetailsById(appointmentId)
                .filter(x -> x.getDoctor().getId().equals(doctor.getId()))
                .orElseThrow(() -> new NotFoundException("Qabul topilmadi"));
        if (a.getStatus() == AppointmentStatus.CANCELLED || a.getStatus() == AppointmentStatus.NO_SHOW) {
            throw new BadRequestException("Bekor qilingan yoki kelmagan qabulga qayta qabul belgilab bo'lmaydi");
        }
        LocalDate today = LocalDate.now(clock);
        if (req.dueDate().isBefore(today)) {
            throw new BadRequestException("Qayta qabul sanasi o'tib ketgan bo'lmasin");
        }
        if (req.dueDate().isAfter(today.plusYears(1))) {
            throw new BadRequestException("Qayta qabul sanasi bir yildan uzoq bo'lmasin");
        }
        String note = req.note() == null || req.note().isBlank() ? null : req.note().trim();

        FollowUp f = followUpRepository.findByAppointment(appointmentId).orElseGet(() -> {
            FollowUp n = new FollowUp();
            n.setAppointment(a);
            n.setPatient(a.getPatient());
            n.setFamilyMember(a.getFamilyMember());
            n.setDoctor(doctor);
            return n;
        });
        if (f.getId() != null && !f.getDueDate().equals(req.dueDate())) {
            f.setRemindedAt(null); // sana o'zgardi: eslatma qaytadan yuboriladi
        }
        f.setDueDate(req.dueDate());
        f.setNote(note);
        followUpRepository.save(f);
        auditService.log(AuditAction.FOLLOW_UP_SET, "follow_up", f.getId(), "qabul #" + appointmentId + ", " + req.dueDate());
        return FollowUpResponse.from(f);
    }

    @Transactional
    public void remove(Long doctorUserId, Long appointmentId) {
        Doctor doctor = doctorByUser(doctorUserId);
        FollowUp f = followUpRepository.findByAppointment(appointmentId)
                .filter(x -> x.getDoctor().getId().equals(doctor.getId()))
                .orElseThrow(() -> new NotFoundException("Qayta qabul topilmadi"));
        followUpRepository.delete(f);
        auditService.log(AuditAction.FOLLOW_UP_REMOVED, "follow_up", f.getId(), "qabul #" + appointmentId);
    }

    /** Shifokorning kelgusi qayta qabullari (hali yozilmaganlari ham, yozilganlari ham). */
    @Transactional(readOnly = true)
    public List<FollowUpResponse> forDoctor(Long doctorUserId) {
        Doctor doctor = doctorByUser(doctorUserId);
        return followUpRepository.findForDoctor(doctor.getId(), LocalDate.now(clock)).stream()
                .map(FollowUpResponse::from).toList();
    }

    /** Bemor uchun: hali yozilmagan qayta qabullar. */
    @Transactional(readOnly = true)
    public List<FollowUpResponse> forPatient(Long patientId) {
        LocalDate today = LocalDate.now(clock);
        return followUpRepository.findForPatient(patientId, today.minusDays(STOP_AFTER_DAYS)).stream()
                .filter(f -> !alreadyBooked(f))
                .map(FollowUpResponse::from).toList();
    }

    /** Kunlik vazifa chaqiradi. Nechta eslatma yuborilganini qaytaradi. */
    @Transactional
    public int sendDueReminders() {
        LocalDate today = LocalDate.now(clock);
        LocalDateTime now = LocalDateTime.now(clock);
        int sent = 0;
        for (FollowUp f : followUpRepository.findDueForReminder(today.minusDays(STOP_AFTER_DAYS),
                today.plusDays(REMIND_DAYS_BEFORE))) {
            f.setRemindedAt(now); // yozilgan bo'lsa ham belgilanadi: qayta tekshirilmaydi
            if (alreadyBooked(f)) continue;
            events.publishEvent(Notices.followUp(f.getPatient(),
                    f.getFamilyMember() == null ? null : f.getFamilyMember().getFullName(),
                    f.getDoctor().getUser().getFullName(), f.getDueDate(), f.getNote()));
            sent++;
        }
        if (sent > 0) {
            log.info("Qayta qabul: {} ta eslatma navbatga qo'yildi", sent);
        }
        return sent;
    }

    private boolean alreadyBooked(FollowUp f) {
        return appointmentRepository.hasLaterBooking(f.getDoctor().getId(), f.getPatient().getId(), f.memberKey(),
                f.getAppointment().getStartAt());
    }

    private Doctor doctorByUser(Long userId) {
        return doctorRepository.findByUserId(userId)
                .orElseThrow(() -> new NotFoundException("Shifokor profili topilmadi"));
    }
}
