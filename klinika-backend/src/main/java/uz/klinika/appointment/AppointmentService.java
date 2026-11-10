package uz.klinika.appointment;

import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import uz.klinika.common.BadRequestException;
import uz.klinika.common.ConflictException;
import uz.klinika.common.NotFoundException;
import uz.klinika.common.PageRequests;
import uz.klinika.common.PageResponse;
import uz.klinika.config.AppProperties;
import uz.klinika.doctor.Doctor;
import uz.klinika.doctor.DoctorRepository;
import uz.klinika.schedule.SlotService;
import uz.klinika.user.UserRepository;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;

@Service
@RequiredArgsConstructor
public class AppointmentService {

    /** V1__init.sql dagi EXCLUDE cheklovining nomi. */
    private static final String OVERLAP_CONSTRAINT = "no_overlapping_appointments";
    private static final int MAX_DOCTOR_RANGE_DAYS = 31;

    private final AppointmentRepository appointmentRepository;
    private final DoctorRepository doctorRepository;
    private final UserRepository userRepository;
    private final SlotService slotService;
    private final AppProperties props;
    private final Clock clock;

    // ===================== BEMOR =====================

    @Transactional
    public AppointmentResponse book(Long patientId, BookAppointmentRequest req) {
        Doctor doctor = doctorRepository.findWithDetailsById(req.doctorId())
                .filter(Doctor::isActive)
                .orElseThrow(() -> new NotFoundException("Shifokor topilmadi"));

        LocalDateTime now = LocalDateTime.now(clock);
        LocalDateTime start = req.startAt();

        // 1. Vaqt qoidalari
        if (!start.isAfter(now)) {
            throw new BadRequestException("O'tgan vaqtga yozilib bo'lmaydi");
        }
        if (start.toLocalDate().isAfter(now.toLocalDate().plusDays(props.booking().maxDaysAhead()))) {
            throw new BadRequestException("Ko'pi bilan " + props.booking().maxDaysAhead() + " kun oldinga yozilish mumkin");
        }
        slotService.assertValidSlot(doctor, start);
        LocalDateTime end = start.plusMinutes(doctor.getSlotMinutes());

        // 2. Tez tekshiruvlar: foydalanuvchiga tushunarli xabar berish uchun
        if (appointmentRepository.patientHasOverlap(patientId, start, end)) {
            throw new ConflictException("Sizda bu vaqtda boshqa qabul bor");
        }
        if (!appointmentRepository.findActiveOverlapping(doctor.getId(), start, end).isEmpty()) {
            throw new ConflictException("Bu vaqt allaqachon band");
        }

        // 3. Asosiy himoya: baza cheklovi. Ikki so'rov bir vaqtda 2-qadamdan o'tib ketsa ham,
        //    PostgreSQL ulardan faqat bittasini saqlaydi, ikkinchisi shu yerda xato beradi.
        Appointment appointment = new Appointment(userRepository.getReferenceById(patientId), doctor, start, end);
        try {
            appointmentRepository.saveAndFlush(appointment);
        } catch (DataIntegrityViolationException e) {
            if (isOverlapViolation(e)) {
                throw new ConflictException("Bu vaqt allaqachon band");
            }
            throw e;
        }
        return AppointmentResponse.from(appointment);
    }

    /** scope = "upcoming" (kelgusi) yoki "past" (o'tgan). */
    @Transactional(readOnly = true)
    public PageResponse<AppointmentResponse> myAppointments(Long patientId, String scope, int page, int size) {
        LocalDateTime now = LocalDateTime.now(clock);
        var result = switch (scope) {
            case "upcoming" -> appointmentRepository.findByPatientIdAndStartAtGreaterThanEqual(
                    patientId, now, PageRequests.of(page, size, Sort.by("startAt").ascending()));
            case "past" -> appointmentRepository.findByPatientIdAndStartAtLessThan(
                    patientId, now, PageRequests.of(page, size, Sort.by("startAt").descending()));
            default -> throw new BadRequestException("scope faqat 'upcoming' yoki 'past' bo'lishi mumkin");
        };
        return PageResponse.from(result.map(AppointmentResponse::from));
    }

    @Transactional
    public AppointmentResponse cancelByPatient(Long patientId, Long appointmentId) {
        Appointment a = load(appointmentId);
        if (!a.getPatient().getId().equals(patientId)) {
            throw new NotFoundException("Qabul topilmadi"); // boshqaning qabuli borligini ham oshkor qilmaymiz
        }
        if (!a.getStatus().isActive()) {
            throw new BadRequestException("Bu qabulni bekor qilib bo'lmaydi (holati: " + a.getStatus() + ")");
        }
        int minHours = props.booking().cancelMinHours();
        if (LocalDateTime.now(clock).plusHours(minHours).isAfter(a.getStartAt())) {
            throw new BadRequestException("Qabulni kamida " + minHours + " soat oldin bekor qilish mumkin");
        }
        a.setStatus(AppointmentStatus.CANCELLED);
        return AppointmentResponse.from(a);
    }

    // ===================== SHIFOKOR =====================

    /** Bugungi qabullar: from=to=bugun. Haftalik: from=dushanba, to=yakshanba. */
    @Transactional(readOnly = true)
    public List<AppointmentResponse> doctorAppointments(Long doctorUserId, LocalDate from, LocalDate to) {
        Doctor doctor = doctorByUser(doctorUserId);
        LocalDate today = LocalDate.now(clock);
        LocalDate f = from != null ? from : today;
        LocalDate t = to != null ? to : f;
        if (t.isBefore(f)) {
            throw new BadRequestException("'to' sanasi 'from' dan oldin bo'lishi mumkin emas");
        }
        if (ChronoUnit.DAYS.between(f, t) > MAX_DOCTOR_RANGE_DAYS) {
            throw new BadRequestException("Oraliq " + MAX_DOCTOR_RANGE_DAYS + " kundan oshmasin");
        }
        return appointmentRepository
                .findByDoctorIdAndStartAtGreaterThanEqualAndStartAtLessThanOrderByStartAtAsc(
                        doctor.getId(), f.atStartOfDay(), t.plusDays(1).atStartOfDay())
                .stream().map(AppointmentResponse::from).toList();
    }

    @Transactional
    public AppointmentResponse confirm(Long doctorUserId, Long appointmentId) {
        Appointment a = loadForDoctor(doctorUserId, appointmentId);
        if (a.getStatus() != AppointmentStatus.PENDING) {
            throw new BadRequestException("Faqat kutilayotgan qabulni tasdiqlash mumkin");
        }
        if (!a.getStartAt().isAfter(LocalDateTime.now(clock))) {
            throw new BadRequestException("Vaqti o'tgan qabulni tasdiqlab bo'lmaydi");
        }
        a.setStatus(AppointmentStatus.CONFIRMED);
        return AppointmentResponse.from(a);
    }

    @Transactional
    public AppointmentResponse complete(Long doctorUserId, Long appointmentId) {
        return finish(doctorUserId, appointmentId, AppointmentStatus.COMPLETED);
    }

    @Transactional
    public AppointmentResponse markNoShow(Long doctorUserId, Long appointmentId) {
        return finish(doctorUserId, appointmentId, AppointmentStatus.NO_SHOW);
    }

    private AppointmentResponse finish(Long doctorUserId, Long appointmentId, AppointmentStatus target) {
        Appointment a = loadForDoctor(doctorUserId, appointmentId);
        if (!a.getStatus().isActive()) {
            throw new BadRequestException("Bu qabulning holatini o'zgartirib bo'lmaydi (holati: " + a.getStatus() + ")");
        }
        if (a.getStartAt().isAfter(LocalDateTime.now(clock))) {
            throw new BadRequestException("Qabul vaqti hali kelmagan");
        }
        a.setStatus(target);
        return AppointmentResponse.from(a);
    }

    // ===================== ADMIN =====================

    @Transactional(readOnly = true)
    public PageResponse<AppointmentResponse> adminSearch(LocalDate date, Long doctorId, AppointmentStatus status,
                                                         int page, int size) {
        Specification<Appointment> spec = Specification.allOf(
                AppointmentSpecs.onDate(date),
                AppointmentSpecs.forDoctor(doctorId),
                AppointmentSpecs.withStatus(status));
        var pageable = PageRequests.of(page, size, Sort.by("startAt").descending());
        return PageResponse.from(appointmentRepository.findAll(spec, pageable).map(AppointmentResponse::from));
    }

    // ===================== yordamchi =====================

    private Appointment load(Long id) {
        return appointmentRepository.findWithDetailsById(id)
                .orElseThrow(() -> new NotFoundException("Qabul topilmadi"));
    }

    private Appointment loadForDoctor(Long doctorUserId, Long appointmentId) {
        Doctor doctor = doctorByUser(doctorUserId);
        Appointment a = load(appointmentId);
        if (!a.getDoctor().getId().equals(doctor.getId())) {
            throw new NotFoundException("Qabul topilmadi");
        }
        return a;
    }

    private Doctor doctorByUser(Long userId) {
        return doctorRepository.findByUserId(userId)
                .orElseThrow(() -> new NotFoundException("Shifokor profili topilmadi"));
    }

    private static boolean isOverlapViolation(DataIntegrityViolationException e) {
        String msg = e.getMostSpecificCause().getMessage();
        return msg != null && msg.contains(OVERLAP_CONSTRAINT);
    }
}
