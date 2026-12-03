package uz.klinika.nps;

import uz.klinika.common.World;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import uz.klinika.appointment.AppointmentRepository;
import uz.klinika.appointment.AppointmentStatus;
import uz.klinika.audit.AuditAction;
import uz.klinika.audit.AuditService;
import uz.klinika.common.BadRequestException;
import uz.klinika.common.ConflictException;
import uz.klinika.common.NotFoundException;
import uz.klinika.doctor.DoctorRepository;
import uz.klinika.report.Period;
import uz.klinika.review.ReviewRepository;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;

/**
 * Qabuldan keyin baholash (NPS). Bemor faqat o'zining tugagan qabulini, 30 kun ichida, bir marta baholaydi.
 * Admin umumiy ko'rsatkich va shifokorlar kesimini, shifokor faqat o'zinikini ko'radi. Izohlarda bemor ismi ko'rsatilmaydi.
 */
@Service
@RequiredArgsConstructor
public class NpsService {

    static final int SURVEY_DAYS = 30;
    private static final int COMMENT_LIMIT = 20;

    private final NpsRepository repository;
    private final World world;
    private final ReviewRepository reviewRepository;
    private final AppointmentRepository appointmentRepository;
    private final DoctorRepository doctorRepository;
    private final AuditService auditService;
    private final JdbcTemplate jdbc;
    private final Clock clock;

    /**
     * Qabuldan keyingi so'rov: har bir tugagan qabul uchun shifokorga baho (1–5), oxirgi 30 kun ichida va hali
     * baholanmaganlar. Klinikani tavsiya qilish savoli (0–10) bemorga faqat bir marta beriladi:
     * hali javob bermagan bo'lsa, birinchi kartochkada.
     */
    @Transactional(readOnly = true)
    public List<NpsDtos.Pending> pending(Long patientId) {
        LocalDateTime since = LocalDateTime.now(clock).minusDays(SURVEY_DAYS);
        var visits = appointmentRepository.findCompletedForPatientSince(patientId, since);
        if (visits.isEmpty()) return List.of();
        var reviewed = new HashSet<Long>();
        for (Object[] row : reviewRepository.ratingsFor(visits.stream().map(a -> a.getId()).toList())) {
            reviewed.add((Long) row[0]);
        }
        boolean askClinic = !repository.existsForPatient(patientId);
        var result = new ArrayList<NpsDtos.Pending>();
        for (var a : visits) {
            if (reviewed.contains(a.getId())) continue;
            result.add(new NpsDtos.Pending(a.getId(), a.getDoctor().getUser().getFullName(),
                    a.getDoctor().getSpecialty().getName(), a.getServiceName(), a.getPersonName(), a.getStartAt(),
                    askClinic && result.isEmpty()));
        }
        return result;
    }

    @Transactional
    public void submit(Long patientId, Long appointmentId, NpsDtos.SubmitRequest req) {
        var a = appointmentRepository.findWithDetailsById(appointmentId)
                .filter(x -> x.getPatient().getId().equals(patientId))
                .orElseThrow(() -> new NotFoundException("Qabul topilmadi"));
        if (a.getStatus() != AppointmentStatus.COMPLETED) {
            throw new BadRequestException("Faqat tugagan qabulni baholash mumkin");
        }
        if (a.getStartAt().isBefore(LocalDateTime.now(clock).minusDays(SURVEY_DAYS))) {
            throw new BadRequestException("Baholash muddati o'tgan (" + SURVEY_DAYS + " kun)");
        }
        if (repository.existsForPatient(patientId)) {
            throw new ConflictException("Siz klinikani allaqachon baholagansiz. Rahmat!");
        }
        NpsResponse n = new NpsResponse();
        n.setAppointmentId(appointmentId);
        n.setPatientId(patientId);
        n.setDoctorId(a.getDoctor().getId());
        n.setScore(req.score());
        n.setComment(req.comment() == null || req.comment().isBlank() ? null : req.comment().trim());
        n.setCreatedAt(LocalDateTime.now(clock));
        repository.save(n);
        auditService.log(AuditAction.NPS_SUBMITTED, "appointment", appointmentId, "baho " + req.score());
    }

    @Transactional(readOnly = true)
    public NpsDtos.Summary adminSummary(LocalDate from, LocalDate to) {
        world.enterReports();
        return summary(Period.of(from, to, clock), null);
    }

    @Transactional(readOnly = true)
    public NpsDtos.Summary doctorSummary(Long doctorUserId, LocalDate from, LocalDate to) {
        world.enterReports();
        Long doctorId = doctorRepository.findByUserId(doctorUserId)
                .orElseThrow(() -> new NotFoundException("Shifokor profili topilmadi")).getId();
        return summary(Period.of(from, to, clock), doctorId);
    }

    private NpsDtos.Summary summary(Period period, Long doctorId) {
        LocalDateTime f = period.fromAt();
        LocalDateTime t = period.toAt();
        String filter = doctorId == null ? "" : " AND doctor_id = " + doctorId.longValue(); // Long: SQL in'ektsiya yo'q

        List<Long> distribution = new ArrayList<>(Collections.nCopies(11, 0L));
        jdbc.query("SELECT score, COUNT(*) FROM nps_responses WHERE created_at >= ? AND created_at < ?" + filter
                + " GROUP BY score", rs -> {
            distribution.set(rs.getInt(1), rs.getLong(2));
        }, f, t);

        long count = distribution.stream().mapToLong(Long::longValue).sum();
        long promoters = distribution.get(9) + distribution.get(10);
        long detractors = 0;
        for (int i = 0; i <= 6; i++) detractors += distribution.get(i);
        long passives = count - promoters - detractors;
        double sum = 0;
        for (int i = 0; i <= 10; i++) sum += (double) i * distribution.get(i);
        double average = count == 0 ? 0 : Math.round(sum / count * 10) / 10.0;

        List<NpsDtos.DoctorNps> byDoctor = doctorId != null ? List.of() : jdbc.query("""
                SELECT d.id, u.full_name, s.name,
                       COUNT(*) AS cnt, AVG(n.score) AS avg_score,
                       SUM(CASE WHEN n.score >= 9 THEN 1 ELSE 0 END) AS promoters,
                       SUM(CASE WHEN n.score <= 6 THEN 1 ELSE 0 END) AS detractors
                FROM nps_responses n
                JOIN doctors d ON d.id = n.doctor_id
                JOIN users u ON u.id = d.user_id
                JOIN specialties s ON s.id = d.specialty_id
                WHERE n.created_at >= ? AND n.created_at < ?
                GROUP BY d.id, u.full_name, s.name
                ORDER BY AVG(n.score) DESC, COUNT(*) DESC
                """, (rs, i) -> {
            long c = rs.getLong("cnt");
            long p = rs.getLong("promoters");
            long dt = rs.getLong("detractors");
            return new NpsDtos.DoctorNps(rs.getLong(1), rs.getString(2), rs.getString(3), c,
                    Math.round(rs.getDouble("avg_score") * 10) / 10.0, score(p, dt, c));
        }, f, t);

        // Diqqat: matn bo'laklari orasida bo'sh joy bo'lishi shart ("< ? ORDER BY"), aks holda PostgreSQL
        // "$2ORDER" ni xato deb rad etadi (avval aynan shu sabab baholar sahifasi ochilmasdi)
        String commentsSql = """
                SELECT n.score, n.comment, u.full_name, n.created_at
                FROM nps_responses n
                JOIN doctors d ON d.id = n.doctor_id
                JOIN users u ON u.id = d.user_id
                WHERE n.comment IS NOT NULL AND n.created_at >= ? AND n.created_at < ?
                """ + filter.replace("doctor_id", "n.doctor_id") + "\nORDER BY n.created_at DESC LIMIT " + COMMENT_LIMIT;
        List<NpsDtos.Comment> comments = jdbc.query(commentsSql,
                (rs, i) -> new NpsDtos.Comment(rs.getInt(1), rs.getString(2), rs.getString(3),
                        rs.getTimestamp(4).toLocalDateTime()), f, t);

        return new NpsDtos.Summary(period.from(), period.to(), count, average, score(promoters, detractors, count),
                promoters, passives, detractors, distribution, byDoctor, comments);
    }

    private static Integer score(long promoters, long detractors, long count) {
        return count == 0 ? null : (int) Math.round((promoters - detractors) * 100.0 / count);
    }
}
