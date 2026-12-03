package uz.klinika.appointment;

import uz.klinika.common.World;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import uz.klinika.common.BadRequestException;
import uz.klinika.common.NotFoundException;
import uz.klinika.common.PageRequests;
import uz.klinika.common.PageResponse;
import uz.klinika.doctor.Doctor;
import uz.klinika.doctor.DoctorRepository;
import uz.klinika.record.MedicalRecordRepository;
import uz.klinika.review.ReviewService;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Qabullarni o'qish: bemor, shifokor, registratura va admin ro'yxatlari. Hech narsani o'zgartirmaydi.
 * Yozish (yozilish, ko'chirish, bekor qilish, holat) {@link AppointmentService}da.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AppointmentQueryService {

    private static final int MAX_DOCTOR_RANGE_DAYS = 31;

    private final AppointmentRepository appointmentRepository;
    private final World world;
    private final DoctorRepository doctorRepository;
    private final ReviewService reviewService;
    private final MedicalRecordRepository recordRepository;
    private final Clock clock;

    // ===================== BEMOR =====================

    /** scope = "upcoming" (kelgusi) yoki "past" (o'tgan). */
    public PageResponse<AppointmentResponse> myAppointments(Long patientId, String scope, int page, int size) {
        LocalDateTime now = LocalDateTime.now(clock);
        var result = switch (scope) {
            case "upcoming" -> appointmentRepository.findByPatientIdAndStartAtGreaterThanEqual(
                    patientId, now, PageRequests.of(page, size, Sort.by("startAt").ascending()));
            case "past" -> appointmentRepository.findByPatientIdAndStartAtLessThan(
                    patientId, now, PageRequests.of(page, size, Sort.by("startAt").descending()));
            default -> throw new BadRequestException("scope faqat 'upcoming' yoki 'past' bo'lishi mumkin");
        };
        // Baholar va tibbiy yozuvlar bor-yo'qligi butun sahifa uchun ikkita so'rovda olinadi (har qabulga alohida emas)
        List<Long> ids = result.getContent().stream().map(Appointment::getId).toList();
        Map<Long, Integer> ratings = reviewService.ratingsForAppointments(ids);
        Set<Long> withRecord = idsWithRecord(ids);
        return PageResponse.from(result.map(a ->
                AppointmentResponse.from(a).with(ratings.get(a.getId()), withRecord.contains(a.getId()))));
    }

    // ===================== SHIFOKOR =====================

    /** Bugungi qabullar: from=to=bugun. Haftalik: from=dushanba, to=yakshanba. */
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
        List<Appointment> list = appointmentRepository
                .findByDoctorIdAndStartAtGreaterThanEqualAndStartAtLessThanOrderByStartAtAsc(
                        doctor.getId(), f.atStartOfDay(), t.plusDays(1).atStartOfDay());
        Set<Long> withRecord = idsWithRecord(list.stream().map(Appointment::getId).toList());
        return list.stream()
                .map(a -> AppointmentResponse.from(a).with(null, withRecord.contains(a.getId())))
                .toList();
    }

    /**
     * Shifokorning barcha qabullari (o'tgan, tugagan, bekor qilingan, kelmagan): sahifalab, yangilari birinchi.
     * Filtrlar ixtiyoriy: holat, bemor ismi, sana oralig'i.
     */
    public PageResponse<AppointmentResponse> doctorHistory(Long doctorUserId, AppointmentStatus status, String q,
                                                           LocalDate from, LocalDate to, int page, int size) {
        Doctor doctor = doctorByUser(doctorUserId);
        if (from != null && to != null && to.isBefore(from)) {
            throw new BadRequestException("'to' sanasi 'from' dan oldin bo'lishi mumkin emas");
        }
        Specification<Appointment> spec = Specification.allOf(
                AppointmentSpecs.forDoctor(doctor.getId()),
                AppointmentSpecs.withStatus(status),
                AppointmentSpecs.between(from, to),
                AppointmentSpecs.personLike(q));
        var result = appointmentRepository.findAll(spec, PageRequests.of(page, size, Sort.by("startAt").descending()));
        Set<Long> withRecord = idsWithRecord(result.getContent().stream().map(Appointment::getId).toList());
        return PageResponse.from(result.map(a -> AppointmentResponse.from(a).with(null, withRecord.contains(a.getId()))));
    }

    // ===================== REGISTRATURA =====================

    /** Registratura uchun bir kunlik ro'yxat, vaqt bo'yicha. */
    public List<AppointmentResponse> dayList(LocalDate date, Long doctorId) {
        LocalDate day = date != null ? date : LocalDate.now(clock);
        Specification<Appointment> spec = Specification.allOf(
                AppointmentSpecs.inWorld(world.demo()), AppointmentSpecs.onDate(day), AppointmentSpecs.forDoctor(doctorId));
        return appointmentRepository.findAll(spec, PageRequests.of(0, 100, Sort.by("startAt").ascending()))
                .map(AppointmentResponse::from).getContent();
    }

    // ===================== ADMIN =====================

    public PageResponse<AppointmentResponse> adminSearch(LocalDate date, Long doctorId, AppointmentStatus status,
                                                         int page, int size) {
        Specification<Appointment> spec = Specification.allOf(
                AppointmentSpecs.inWorld(world.demo()),
                AppointmentSpecs.onDate(date),
                AppointmentSpecs.forDoctor(doctorId),
                AppointmentSpecs.withStatus(status));
        var pageable = PageRequests.of(page, size, Sort.by("startAt").descending());
        return PageResponse.from(appointmentRepository.findAll(spec, pageable).map(AppointmentResponse::from));
    }

    // ===================== yordamchi =====================

    private Set<Long> idsWithRecord(List<Long> appointmentIds) {
        return appointmentIds.isEmpty() ? Set.of()
                : new HashSet<>(recordRepository.appointmentIdsWithRecord(appointmentIds));
    }

    private Doctor doctorByUser(Long userId) {
        return doctorRepository.findByUserId(userId)
                .orElseThrow(() -> new NotFoundException("Shifokor profili topilmadi"));
    }
}
