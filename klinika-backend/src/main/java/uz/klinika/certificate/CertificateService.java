package uz.klinika.certificate;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import uz.klinika.appointment.Appointment;
import uz.klinika.appointment.AppointmentRepository;
import uz.klinika.appointment.AppointmentStatus;
import uz.klinika.audit.AuditAction;
import uz.klinika.audit.AuditService;
import uz.klinika.common.BadRequestException;
import uz.klinika.common.ConflictException;
import uz.klinika.common.I18n;
import uz.klinika.common.World;
import uz.klinika.user.UserRepository;
import org.springframework.data.domain.PageRequest;
import uz.klinika.common.NotFoundException;
import uz.klinika.notification.NotificationTexts;
import uz.klinika.record.MedicalRecordRepository;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

import static uz.klinika.common.I18n.pick;

@Service
@RequiredArgsConstructor
public class CertificateService {

    private final CertificateRepository repository;
    private final AppointmentRepository appointmentRepository;
    private final MedicalRecordRepository recordRepository;
    private final CertificatePdfService pdfService;
    private final AuditService auditService;
    private final JdbcTemplate jdbc;
    private final Clock clock;
    private final World world;
    private final UserRepository userRepository;

    @Transactional
    public CertificateDtos.Response issue(Long doctorUserId, Long appointmentId, CertificateDtos.IssueRequest req) {
        Appointment a = doctorsAppointment(doctorUserId, appointmentId);
        if (a.getStatus() == AppointmentStatus.CANCELLED || a.getStatus() == AppointmentStatus.NO_SHOW) {
            throw new BadRequestException("Bekor qilingan yoki kelmagan qabul uchun ma'lumotnoma berib bo'lmaydi");
        }
        String l = I18n.safe(req.lang());
        String person = a.getPersonName();
        String doctor = a.getDoctor().getUser().getFullName();
        String specialty = NotificationTexts.specialty(a.getDoctor().getSpecialty().getName(), l);
        String visit = CertificatePdfService.day(a.getStartAt().toLocalDate());
        String note = req.note() == null || req.note().isBlank() ? null : req.note().trim();
        LocalDate from = req.validFrom();
        LocalDate to = req.validTo();

        String title;
        StringBuilder body = new StringBuilder();
        switch (req.type()) {
            case VISIT -> {
                title = pick(l, "Qabulga kelgani haqida ma'lumotnoma", "Справка о посещении", "Certificate of attendance");
                body.append(pick(l,
                        person + " " + visit + " kuni «BaxaMed» klinikasida " + doctor + " (" + specialty + ") qabulida bo'ldi.",
                        person + " " + visit + " посетил(а) клинику «BaxaMed» на приёме врача " + doctor + " (" + specialty + ").",
                        person + " attended an appointment with " + doctor + " (" + specialty + ") at BaxaMed clinic on " + visit + "."));
                from = to = null;
            }
            case SICK_LEAVE -> {
                if (from == null || to == null) {
                    throw new BadRequestException("Ozod qilish muddatini (boshlanish va tugash sanasi) kiriting");
                }
                if (to.isBefore(from)) {
                    throw new BadRequestException("Tugash sanasi boshlanishidan oldin bo'lishi mumkin emas");
                }
                long days = ChronoUnit.DAYS.between(from, to) + 1;
                if (days > 60) {
                    throw new BadRequestException("Ozod qilish muddati 60 kundan oshmasin");
                }
                String f = CertificatePdfService.day(from);
                String t2 = CertificatePdfService.day(to);
                title = pick(l, "Ish / o'qishdan ozod etish ma'lumotnomasi", "Справка об освобождении", "Sick leave certificate");
                body.append(pick(l,
                        person + " " + visit + " kuni shifokor ko'rigidan o'tdi. Sog'lig'i sababli " + f + " dan " + t2
                                + " gacha (" + days + " kun) ish/o'qishdan ozod etiladi.",
                        person + " осмотрен(а) врачом " + visit + ". По состоянию здоровья освобождается от работы/учёбы с "
                                + f + " по " + t2 + " (" + days + " дн.).",
                        person + " was examined by a doctor on " + visit + " and is excused from work/school for health reasons from "
                                + f + " to " + t2 + " (" + days + (days == 1 ? " day" : " days") + ")."));
            }
            case HEALTHY -> {
                title = pick(l, "Sog'lig'i haqida ma'lumotnoma", "Справка о состоянии здоровья", "Health certificate");
                body.append(pick(l,
                        person + " " + visit + " kuni shifokor ko'rigidan o'tdi. Ko'rik vaqtida o'tkir kasallik belgilari aniqlanmadi.",
                        person + " осмотрен(а) врачом " + visit + ". Признаков острых заболеваний на момент осмотра не выявлено.",
                        person + " was examined by a doctor on " + visit + ". No signs of acute illness were found at the time of examination."));
                if (note != null) {
                    body.append(pick(l, "\nMaqsad: ", "\nНазначение: ", "\nPurpose: ")).append(note);
                }
            }
            case CUSTOM -> {
                if (req.title() == null || req.title().isBlank() || note == null) {
                    throw new BadRequestException("Sarlavha va matnni kiriting");
                }
                title = req.title().trim();
                body.append(note);
            }
            default -> throw new BadRequestException("Noma'lum turi");
        }
        if (req.includeDiagnosis()) {
            recordRepository.findDetailedByAppointmentId(appointmentId).ifPresent(r -> {
                if (r.getDiagnosis() != null && !r.getDiagnosis().isBlank()) {
                    body.append(pick(l, "\nTashxis: ", "\nДиагноз: ", "\nDiagnosis: ")).append(r.getDiagnosis().trim());
                }
            });
        }

        Certificate c = new Certificate();
        c.setLang(l);
        Long seq = jdbc.queryForObject("select nextval('certificate_number_seq')", Long.class);
        LocalDateTime now = LocalDateTime.now(clock);
        c.setNumber("BM-" + now.getYear() + "-" + String.format("%06d", seq));
        c.setToken(UUID.randomUUID().toString().replace("-", ""));
        c.setAppointmentId(a.getId());
        c.setPatientId(a.getPatient().getId());
        c.setFamilyMemberId(a.getFamilyMemberId());
        c.setDoctorId(a.getDoctor().getId());
        c.setType(req.type());
        c.setPersonName(person);
        c.setDoctorName(doctor);
        c.setSpecialty(specialty);
        c.setTitle(title);
        c.setBody(body.toString());
        c.setValidFrom(from);
        c.setValidTo(to);
        c.setIssuedAt(now);
        repository.save(c);
        auditService.log(AuditAction.CERTIFICATE_ISSUED, "certificate", c.getId(), c.getNumber() + " " + req.type());
        return CertificateDtos.Response.from(c);
    }

    @Transactional(readOnly = true)
    public List<CertificateDtos.Response> forAppointment(Long doctorUserId, Long appointmentId) {
        doctorsAppointment(doctorUserId, appointmentId);
        return repository.findForAppointment(appointmentId).stream().map(CertificateDtos.Response::from).toList();
    }

    @Transactional(readOnly = true)
    public List<CertificateDtos.Response> mine(Long patientId) {
        return repository.findForPatient(patientId).stream().map(CertificateDtos.Response::from).toList();
    }

    @Transactional(readOnly = true)
    public byte[] pdfForPatient(Long patientId, Long id) {
        Certificate c = repository.findById(id).filter(x -> x.getPatientId().equals(patientId))
                .orElseThrow(() -> new NotFoundException("Ma'lumotnoma topilmadi"));
        return pdfService.build(c);
    }

    @Transactional(readOnly = true)
    public byte[] pdfForDoctor(Long doctorUserId, Long id) {
        Certificate c = repository.findById(id).orElseThrow(() -> new NotFoundException("Ma'lumotnoma topilmadi"));
        doctorsAppointment(doctorUserId, c.getAppointmentId());
        return pdfService.build(c);
    }

    @Transactional
    public CertificateDtos.Response revokeByDoctor(Long doctorUserId, Long id, String reason) {
        Certificate c = repository.findById(id).orElseThrow(() -> new NotFoundException("Ma'lumotnoma topilmadi"));
        doctorsAppointment(doctorUserId, c.getAppointmentId());
        return revoke(c, reason);
    }

    @Transactional
    public CertificateDtos.Response revokeByAdmin(Long id, String reason) {
        Certificate c = repository.findById(id).orElseThrow(() -> new NotFoundException("Ma'lumotnoma topilmadi"));
        world.check(userRepository.findById(c.getPatientId()).orElse(null));
        return revoke(c, reason);
    }

    private CertificateDtos.Response revoke(Certificate c, String reason) {
        if (c.getRevokedAt() != null) {
            throw new ConflictException("Ma'lumotnoma allaqachon bekor qilingan");
        }
        c.setRevokedAt(LocalDateTime.now(clock));
        c.setRevokedReason(reason == null || reason.isBlank() ? null : reason.trim());
        auditService.log(AuditAction.CERTIFICATE_REVOKED, "certificate", c.getId(), c.getNumber());
        return CertificateDtos.Response.from(c);
    }

    /** Ommaviy tekshiruv (QR): faqat zarur ma'lumot, ism qisqartirilgan. */
    @Transactional(readOnly = true)
    public CertificateDtos.Verification verify(String token) {
        String clean = token == null ? "" : token.toLowerCase(Locale.ROOT).replaceAll("[^0-9a-f]", "");
        if (clean.length() < 8) return CertificateDtos.Verification.notFound();
        java.util.Optional<Certificate> found = repository.findByToken(clean);
        if (found.isEmpty() && clean.length() < 32) {
            // Eski PDF'larda havola ikki qatorga bo'linib, ko'ruvchi faqat boshini ochardi: boshlanishi yagona bo'lsa, o'sha
            List<Certificate> byPrefix = repository.findByTokenPrefix(clean, PageRequest.of(0, 2));
            if (byPrefix.size() == 1) found = java.util.Optional.of(byPrefix.get(0));
        }
        return found.map(this::verification).orElseGet(CertificateDtos.Verification::notFound);
    }

    private CertificateDtos.Verification verification(Certificate c) {
        LocalDate today = LocalDate.now(clock);
        String state = c.getRevokedAt() != null ? "REVOKED"
                : c.getValidTo() != null && c.getValidTo().isBefore(today) ? "EXPIRED"
                : c.getValidFrom() != null && c.getValidFrom().isAfter(today) ? "UPCOMING"
                : "VALID";
        return new CertificateDtos.Verification(true, c.getRevokedAt() == null, c.getNumber(), c.getTitle(),
                mask(c.getPersonName()), c.getDoctorName(), c.getValidFrom(), c.getValidTo(), c.getIssuedAt(),
                c.getRevokedAt() != null, c.getType(), c.getSpecialty(), c.getRevokedAt(), state);
    }

    // ===================== ADMIN =====================

    @Transactional(readOnly = true)
    public uz.klinika.common.PageResponse<CertificateDtos.AdminRow> adminSearch(String q, String state, int page) {
        String needle = q == null || q.isBlank() ? "" : "%" + q.trim().toLowerCase(Locale.ROOT) + "%";
        String st = "ACTIVE".equals(state) || "REVOKED".equals(state) ? state : "ALL";
        return uz.klinika.common.PageResponse.from(repository.search(world.demo(), needle, st, PageRequest.of(Math.max(page, 0), 30))
                .map(CertificateDtos.AdminRow::from));
    }

    @Transactional(readOnly = true)
    public byte[] pdfForAdmin(Long id) {
        Certificate c = repository.findById(id).orElseThrow(() -> new NotFoundException("Ma'lumotnoma topilmadi"));
        world.check(userRepository.findById(c.getPatientId()).orElse(null));
        return pdfService.build(c);
    }

    /** "Aliyev Valijon Karimovich" → "A***** V*****" */
    static String mask(String fullName) {
        StringBuilder sb = new StringBuilder();
        String[] parts = fullName.trim().split("\\s+");
        for (int i = 0; i < Math.min(parts.length, 2); i++) {
            if (i > 0) {
                sb.append(' ');
            }
            sb.append(parts[i].charAt(0)).append("*****");
        }
        return sb.toString();
    }

    private Appointment doctorsAppointment(Long doctorUserId, Long appointmentId) {
        Appointment a = appointmentRepository.findWithDetailsById(appointmentId)
                .orElseThrow(() -> new NotFoundException("Qabul topilmadi"));
        if (!a.getDoctor().getUser().getId().equals(doctorUserId)) {
            throw new NotFoundException("Qabul topilmadi");
        }
        return a;
    }
}
