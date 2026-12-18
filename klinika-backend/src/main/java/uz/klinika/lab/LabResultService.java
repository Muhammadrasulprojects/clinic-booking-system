package uz.klinika.lab;

import uz.klinika.common.World;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import uz.klinika.appointment.Appointment;
import uz.klinika.appointment.AppointmentRepository;
import uz.klinika.appointment.AppointmentStatus;
import uz.klinika.audit.AuditAction;
import uz.klinika.audit.AuditService;
import uz.klinika.common.BadRequestException;
import uz.klinika.common.ForbiddenException;
import uz.klinika.common.NotFoundException;
import uz.klinika.doctor.Doctor;
import uz.klinika.doctor.DoctorRepository;
import uz.klinika.orders.ClinicalOrder;
import uz.klinika.storage.FileStorage;
import uz.klinika.user.User;
import uz.klinika.user.UserRepository;

import java.io.IOException;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * Tahlil natijalari (PDF yoki rasm). Kim nimani qila oladi:
 * - shifokor: o'z qabuliga fayl biriktiradi, o'zi qabul qilgan bemorning barcha natijalarini ko'radi;
 * - registrator: faqat yuklaydi (laboratoriya qog'ozini skanerlab), keyin ochib ko'ra olmaydi;
 * - bemor: o'z akkauntidagi natijalarni ko'radi va yuklab oladi.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class LabResultService {

    private static final long MAX_SIZE = 10L * 1024 * 1024;

    private final LabResultRepository labRepository;
    private final World world;
    private final AppointmentRepository appointmentRepository;
    private final DoctorRepository doctorRepository;
    private final UserRepository userRepository;
    private final FileStorage storage;
    private final AuditService auditService;
    private final Clock clock;
    private final org.springframework.jdbc.core.JdbcTemplate jdbc;

    // ===================== yuklash =====================

    @Transactional
    public LabResultResponse uploadByDoctor(Long doctorUserId, Long appointmentId, String title, MultipartFile file) {
        Doctor doctor = doctorByUser(doctorUserId);
        Appointment a = appointmentRepository.findWithDetailsById(appointmentId)
                .filter(x -> x.getDoctor().getId().equals(doctor.getId()))
                .orElseThrow(() -> new NotFoundException("Qabul topilmadi"));
        return store(a, doctorUserId, title, file, null);
    }

    @Transactional
    public LabResultResponse uploadByStaff(Long staffUserId, Long appointmentId, String title, MultipartFile file) {
        Appointment a = appointmentRepository.findWithDetailsById(appointmentId)
                .orElseThrow(() -> new NotFoundException("Qabul topilmadi"));
        world.check(a.getPatient());
        return store(a, staffUserId, title, file, null);
    }

    /** Laborant buyurtma bo'yicha natija yuklaydi (OrderService chaqiradi, holatni o'sha yerda boshqaradi). */
    @Transactional
    public LabResultResponse uploadForOrder(Long laborantId, ClinicalOrder order, String title, MultipartFile file) {
        return store(order.getAppointment(), laborantId, title, file, order);
    }

    private LabResultResponse store(Appointment a, Long uploaderId, String title, MultipartFile file,
                                    ClinicalOrder order) {
        if (a.getStatus() == AppointmentStatus.CANCELLED) {
            throw new BadRequestException("Bekor qilingan qabulga fayl biriktirib bo'lmaydi");
        }
        String cleanTitle = title == null ? "" : title.trim();
        if (cleanTitle.isEmpty() || cleanTitle.length() > 150) {
            throw new BadRequestException("Tahlil nomini kiriting (150 belgigacha)");
        }
        if (file == null || file.isEmpty()) {
            throw new BadRequestException("Fayl tanlanmagan");
        }
        if (file.getSize() > MAX_SIZE) {
            throw new BadRequestException("Fayl hajmi 10 MB dan oshmasin");
        }
        byte[] data;
        try {
            data = file.getBytes();
        } catch (IOException e) {
            throw new BadRequestException("Faylni o'qib bo'lmadi");
        }
        // Brauzer aytgan turga ishonmaymiz: fayl boshidagi baytlar bo'yicha o'zimiz aniqlaymiz
        FileKind kind = FileKind.detect(data);
        if (kind == null) {
            throw new BadRequestException("Faqat PDF, JPG yoki PNG fayl yuklash mumkin");
        }

        User uploader = userRepository.findById(uploaderId)
                .orElseThrow(() -> new NotFoundException("Foydalanuvchi topilmadi"));
        String key = "lab/" + LocalDate.now(clock).getYear() + "/" + UUID.randomUUID() + "." + kind.extension;
        storage.put(key, data, kind.contentType);

        LabResult result = new LabResult();
        result.setPatient(a.getPatient());
        result.setFamilyMember(a.getFamilyMember());
        result.setAppointment(a);
        result.setOrder(order);
        result.setTitle(cleanTitle);
        result.setFileName(safeName(file.getOriginalFilename(), kind));
        result.setContentType(kind.contentType);
        result.setSizeBytes(data.length);
        result.setStorageKey(key);
        result.setUploadedBy(uploaderId);
        result.setUploadedByName(uploader.getFullName());
        labRepository.save(result);
        auditService.log(AuditAction.LAB_RESULT_UPLOADED, "lab_result", result.getId(), "qabul #" + a.getId());
        return LabResultResponse.from(result);
    }

    // ===================== shifokor =====================

    /** memberId: oila a'zosi (null = akkaunt egasining o'zi). */
    @Transactional(readOnly = true)
    public List<LabResultResponse> listForDoctor(Long doctorUserId, Long patientId, Long memberId) {
        assertTreats(doctorByUser(doctorUserId), patientId);
        return labRepository.findByPatient(patientId).stream()
                .filter(l -> Objects.equals(l.getFamilyMemberId(), memberId))
                .map(LabResultResponse::from).toList();
    }

    @Transactional
    public LabFile downloadForDoctor(Long doctorUserId, Long id) {
        LabResult result = load(id);
        assertTreats(doctorByUser(doctorUserId), result.getPatient().getId());
        auditService.log(AuditAction.LAB_RESULT_DOWNLOADED, "lab_result", id, null);
        return file(result);
    }

    /**
     * Faqat yuklagan shifokorning o'zi "o'chira" oladi (xato fayl yuklangan bo'lsa). 16.12: yozuv va fayl saqlanadi,
     * faqat hamma ro'yxatdan yashiriladi; admin ko'radi va qaytara oladi — hech narsa yo'qolmaydi.
     */
    @Transactional
    public void deleteByDoctor(Long doctorUserId, Long id) {
        LabResult result = load(id);
        assertTreats(doctorByUser(doctorUserId), result.getPatient().getId());
        if (!result.getUploadedBy().equals(doctorUserId)) {
            throw new ForbiddenException("Faqat o'zingiz yuklagan faylni o'chira olasiz");
        }
        result.setDeletedAt(LocalDateTime.now(clock));
        result.setDeletedBy(doctorUserId);
        auditService.log(AuditAction.LAB_RESULT_DELETED, "lab_result", id, result.getTitle());
    }

    // ===================== admin: o'chirilgan fayllar (16.12) =====================

    public record DeletedFile(Long id, String title, String fileName, long sizeBytes, String patientName,
                              String uploadedByName, LocalDateTime createdAt, LocalDateTime deletedAt, String deletedByName) {
    }

    @Transactional(readOnly = true)
    public List<DeletedFile> deleted() {
        return jdbc.query("""
                SELECT r.id, r.title, r.file_name, r.size_bytes, COALESCE(fm.full_name, p.full_name) AS patient_name,
                       r.uploaded_by_name, r.created_at, r.deleted_at, d.full_name AS deleted_by_name
                  FROM lab_results r
                  JOIN users p ON p.id = r.patient_id
                  LEFT JOIN family_members fm ON fm.id = r.family_member_id
                  LEFT JOIN users d ON d.id = r.deleted_by
                 WHERE r.deleted_at IS NOT NULL AND p.demo = ?
                 ORDER BY r.deleted_at DESC LIMIT 200
                """, (rs, n) -> new DeletedFile(rs.getLong("id"), rs.getString("title"), rs.getString("file_name"),
                rs.getLong("size_bytes"), rs.getString("patient_name"), rs.getString("uploaded_by_name"),
                rs.getTimestamp("created_at").toLocalDateTime(), rs.getTimestamp("deleted_at").toLocalDateTime(),
                rs.getString("deleted_by_name")), world.demo());
    }

    /** Admin o'chirilgan natijani qaytaradi: bemor va shifokor yana ko'radi. */
    @Transactional
    public void restore(Long id) {
        int n = jdbc.update("""
                UPDATE lab_results r SET deleted_at = NULL, deleted_by = NULL
                  FROM users p WHERE p.id = r.patient_id AND r.id = ? AND r.deleted_at IS NOT NULL AND p.demo = ?
                """, id, world.demo());
        if (n == 0) throw new NotFoundException("Fayl topilmadi");
        auditService.log(AuditAction.LAB_RESULT_RESTORED, "lab_result", id, null);
    }

    /** Admin o'chirilgan faylni ochib ko'radi (qaytarishdan oldin). */
    @Transactional(readOnly = true)
    public LabFile deletedFile(Long id) {
        List<LabFile> found = jdbc.query("""
                SELECT r.storage_key, r.file_name, r.content_type FROM lab_results r JOIN users p ON p.id = r.patient_id
                 WHERE r.id = ? AND r.deleted_at IS NOT NULL AND p.demo = ?
                """, (rs, n) -> new LabFile(storage.get(rs.getString("storage_key")), rs.getString("file_name"),
                rs.getString("content_type")), id, world.demo());
        if (found.isEmpty()) throw new NotFoundException("Fayl topilmadi");
        return found.get(0);
    }

    // ===================== xodim kartasi =====================

    @Transactional(readOnly = true)
    public List<LabResultResponse> listForStaff(Long patientId, Long memberId) {
        world.patient(patientId);
        return labRepository.findByPatient(patientId).stream()
                .filter(l -> Objects.equals(l.getFamilyMemberId(), memberId))
                .map(LabResultResponse::from).toList();
    }

    @Transactional
    public LabFile downloadForStaff(Long id) {
        LabResult result = load(id);
        world.patient(result.getPatient().getId());
        auditService.log(AuditAction.LAB_RESULT_DOWNLOADED, "lab_result", id, null);
        return file(result);
    }

    // ===================== bemor =====================

    @Transactional(readOnly = true)
    public List<LabResultResponse> mine(Long patientId) {
        return labRepository.findByPatient(patientId).stream().map(LabResultResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public LabFile downloadMine(Long patientId, Long id) {
        LabResult result = load(id);
        if (!result.getPatient().getId().equals(patientId)) {
            throw new NotFoundException("Fayl topilmadi"); // boshqaning fayli borligini ham oshkor qilmaymiz
        }
        return file(result);
    }

    // ===================== yordamchi =====================

    private LabFile file(LabResult result) {
        return new LabFile(storage.get(result.getStorageKey()), result.getFileName(), result.getContentType());
    }

    private LabResult load(Long id) {
        return labRepository.findDetailedById(id).orElseThrow(() -> new NotFoundException("Fayl topilmadi"));
    }

    /** 16.4 dan: istalgan shifokor shu dunyodagi bemorning tahlillarini ko'radi (nomi tarixiy). */
    private void assertTreats(Doctor doctor, Long patientId) {
        world.patient(patientId);
    }

    private Doctor doctorByUser(Long userId) {
        return doctorRepository.findByUserId(userId)
                .orElseThrow(() -> new NotFoundException("Shifokor profili topilmadi"));
    }

    /** Fayl nomidan yo'l belgilari va boshqaruv belgilarini olib tashlaydi. */
    private static String safeName(String original, FileKind kind) {
        String name = original == null ? "" : original.replaceAll("[\\\\/\\p{Cntrl}\"]", "_").trim();
        if (name.isEmpty()) name = "tahlil." + kind.extension;
        return name.length() > 200 ? name.substring(name.length() - 200) : name;
    }

    /** Ruxsat etilgan fayl turlari va ularning boshlang'ich baytlari ("magic bytes"). */
    enum FileKind {
        PDF("application/pdf", "pdf", new int[]{0x25, 0x50, 0x44, 0x46}),            // %PDF
        JPEG("image/jpeg", "jpg", new int[]{0xFF, 0xD8, 0xFF}),
        PNG("image/png", "png", new int[]{0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A});

        final String contentType;
        final String extension;
        private final int[] signature;

        FileKind(String contentType, String extension, int[] signature) {
            this.contentType = contentType;
            this.extension = extension;
            this.signature = signature;
        }

        static FileKind detect(byte[] data) {
            for (FileKind kind : values()) {
                if (data.length < kind.signature.length) continue;
                boolean match = true;
                for (int i = 0; i < kind.signature.length; i++) {
                    if ((data[i] & 0xFF) != kind.signature[i]) {
                        match = false;
                        break;
                    }
                }
                if (match) return kind;
            }
            return null;
        }
    }
}
