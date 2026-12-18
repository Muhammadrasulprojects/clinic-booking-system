package uz.klinika.record;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import uz.klinika.appointment.Appointment;
import uz.klinika.appointment.AppointmentRepository;
import uz.klinika.appointment.AppointmentStatus;
import uz.klinika.audit.AuditAction;
import uz.klinika.audit.AuditService;
import uz.klinika.common.BadRequestException;
import uz.klinika.common.I18n;
import uz.klinika.common.NotFoundException;
import uz.klinika.common.World;
import uz.klinika.config.AppProperties;
import uz.klinika.doctor.Doctor;
import uz.klinika.doctor.DoctorRepository;
import uz.klinika.medication.MedicationPlanService;
import uz.klinika.stock.PrescriptionDispenseService;
import uz.klinika.stock.StockService;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

/**
 * Tibbiy yozuvlar. Kim nimani ko'ra oladi:
 * - bemor faqat o'z akkauntidagi yozuvlarni (o'zi va oila a'zolari);
 * - shifokor o'z qabullari bo'yicha yozadi va o'zi qabul qilgan bemorning klinikadagi butun tarixini ko'radi;
 * - admin va registrator tibbiy yozuvlarni ko'rmaydi (shifokor siri).
 *
 * Tahrirlash qoidasi: yozuv yaratilgandan keyin 24 soat (app.record.free-edit-hours) erkin tahrirlanadi.
 * Undan keyin u "yopiladi": o'zgartirish uchun sabab yozish shart va eski holati tarixda saqlanadi.
 * Tibbiy hujjatni iz qoldirmasdan o'zgartirib bo'lmasligi kerak.
 */
@Service
@RequiredArgsConstructor
public class RecordService {

    private static final int ICD_SEARCH_LIMIT = 15;
    private static final int MIN_REASON_LENGTH = 5;

    private final MedicalRecordRepository recordRepository;
    private final Icd10Repository icd10Repository;
    private final AppointmentRepository appointmentRepository;
    private final DoctorRepository doctorRepository;
    private final PrescriptionPdfService pdfService;
    private final MedicationPlanService medicationPlanService;
    private final StockService stockService;
    private final PrescriptionDispenseService prescriptionDispenseService;
    private final AuditService auditService;
    private final World world;
    private final ObjectMapper objectMapper;
    private final AppProperties props;
    private final Clock clock;

    // ===================== SHIFOKOR =====================

    /** Yozuv bo'lsa o'zi, bo'lmasa to'ldirish uchun bo'sh shakl qaytadi. */
    @Transactional(readOnly = true)
    public RecordResponse getForDoctor(Long doctorUserId, Long appointmentId) {
        Appointment a = doctorsAppointment(doctorUserId, appointmentId);
        return recordRepository.findDetailedByAppointmentId(appointmentId)
                .map(this::toResponse)
                .orElseGet(() -> RecordResponse.draft(a));
    }

    /** Yozuvni yaratadi yoki yangilaydi. Retsept qatorlari to'liq almashtiriladi. */
    @Transactional
    public RecordResponse save(Long doctorUserId, Long appointmentId, RecordRequest req) {
        Appointment a = doctorsAppointment(doctorUserId, appointmentId);
        assertVisitHappened(a);

        MedicalRecord record = recordRepository.findDetailedByAppointmentId(appointmentId)
                .orElseGet(() -> new MedicalRecord(a));
        boolean isNew = record.getId() == null;
        boolean locked = !isNew && isLocked(record);

        if (locked) {
            String reason = blankToNull(req.amendReason());
            if (reason == null || reason.length() < MIN_REASON_LENGTH) {
                throw new BadRequestException("Karta yopilgan. Tuzatish sababini yozing (kamida "
                        + MIN_REASON_LENGTH + " ta belgi)");
            }
            if (sameContent(record, req)) {
                throw new BadRequestException("Hech narsa o'zgartirilmagan");
            }
            // O'zgarishdan OLDINGI holat saqlanadi: keyin "avval nima yozilgan edi" degan savolga javob bo'ladi
            record.getRevisions().add(new RecordRevision(
                    record, a.getDoctor().getUser().getFullName(), reason, snapshot(record)));
        }

        record.setComplaints(blankToNull(req.complaints()));
        record.setDiagnosis(req.diagnosis().trim());
        record.setIcd10Code(blankToNull(req.icd10Code()));
        record.setRecommendations(blankToNull(req.recommendations()));

        record.getItems().clear();
        int order = 0;
        for (RecordRequest.Item item : req.items()) {
            PrescriptionItem p = new PrescriptionItem();
            p.setRecord(record);
            p.setSortOrder(order++);
            p.setDrugName(item.drugName().trim());
            p.setDosage(blankToNull(item.dosage()));
            p.setFrequency(blankToNull(item.frequency()));
            p.setDuration(blankToNull(item.duration()));
            p.setNote(blankToNull(item.note()));
            // Har biri alohida saqlanadi ("kuniga 2 mahal" kunsiz ham ma'noli). Eslatma faqat ikkalasi bo'lsa yoqiladi.
            boolean scheduled = item.timesPerDay() != null && item.days() != null;
            p.setTimesPerDay(item.timesPerDay());
            p.setDays(item.days());
            if (item.stockItemId() != null) {
                if (!stockService.itemExists(item.stockItemId())) {
                    throw new BadRequestException("Ombordagi mahsulot topilmadi: " + item.drugName());
                }
                p.setStockItemId(item.stockItemId());
                p.setQuantity(item.quantity() != null ? item.quantity()
                        : scheduled ? BigDecimal.valueOf((long) item.timesPerDay() * item.days())
                        : BigDecimal.ONE);
            }
            record.getItems().add(p);
        }
        MedicalRecord saved = recordRepository.saveAndFlush(record);
        medicationPlanService.rebuild(saved, a);
        prescriptionDispenseService.autoDispense(a.getDoctor().getUser().getId(), appointmentId);
        AuditAction action = isNew ? AuditAction.RECORD_CREATED
                : locked ? AuditAction.RECORD_AMENDED : AuditAction.RECORD_UPDATED;
        auditService.log(action, "medical_record", saved.getId(), "qabul #" + appointmentId);
        return toResponse(saved);
    }

    /** Tuzatishlar tarixi, eski holatlari bilan. Faqat shu qabulning shifokori ko'radi. */
    @Transactional(readOnly = true)
    public List<RevisionResponse> revisions(Long doctorUserId, Long appointmentId) {
        doctorsAppointment(doctorUserId, appointmentId);
        MedicalRecord record = recordRepository.findDetailedByAppointmentId(appointmentId)
                .orElseThrow(() -> new NotFoundException("Tibbiy yozuv topilmadi"));
        return record.getRevisions().stream()
                .map(v -> {
                    try {
                        return new RevisionResponse(v.getId(), v.getEditedByName(), v.getReason(), v.getCreatedAt(),
                                objectMapper.readTree(v.getSnapshot()));
                    } catch (JsonProcessingException e) {
                        return new RevisionResponse(v.getId(), v.getEditedByName(), v.getReason(), v.getCreatedAt(), null);
                    }
                })
                .toList();
    }

    /**
     * Bitta kishining klinikadagi barcha tibbiy yozuvlari (boshqa shifokorlarniki ham).
     * 16.4 dan: istalgan shifokor (shu dunyodagi) ko'ra oladi; har bir ko'rish jurnalga yoziladi.
     * memberId: oila a'zosi (null = akkaunt egasining o'zi). Ona va bolaning tarixi aralashmaydi.
     */
    @Transactional
    public List<RecordResponse> patientRecordsForDoctor(Long doctorUserId, Long patientId, Long memberId) {
        doctorByUser(doctorUserId);
        return recordsForStaff(patientId, memberId);
    }

    /** Xodim (shifokor, registrator, laborant, admin): bitta kishining barcha yozuvlari, ko'rish jurnalga yoziladi. */
    @Transactional
    public List<RecordResponse> recordsForStaff(Long patientId, Long memberId) {
        world.patient(patientId);
        auditService.log(AuditAction.RECORD_HISTORY_VIEWED, "patient", patientId,
                memberId == null ? null : "oila a'zosi #" + memberId);
        return recordRepository.findDetailedByPatientId(patientId).stream()
                .filter(r -> Objects.equals(r.getAppointment().getFamilyMemberId(), memberId))
                .map(this::toResponse).toList();
    }

    @Transactional
    public byte[] pdfForDoctor(Long doctorUserId, Long appointmentId) {
        doctorsAppointment(doctorUserId, appointmentId);
        RecordResponse record = existingRecord(appointmentId);
        auditService.log(AuditAction.RECORD_PDF_DOWNLOADED, "medical_record", record.id(), "qabul #" + appointmentId);
        return pdfService.build(record);
    }

    @Transactional(readOnly = true)
    public List<Icd10Response> searchIcd10(String q) {
        if (q == null || q.isBlank()) return List.of();
        String needle = q.trim().toLowerCase(Locale.ROOT).replace("ʻ", "'").replace("‘", "'").replace("’", "'")
                .replace("`", "'").replace("%", "").replace("_", "");
        if (needle.isEmpty()) return List.of();
        String pattern = "%" + needle + "%";
        String code = needle.replace(".", "").replace(" ", "") + "%";
        String lang = I18n.lang();
        return icd10Repository.search(pattern, code, PageRequest.of(0, ICD_SEARCH_LIMIT)).stream()
                .map(c -> new Icd10Response(c.getCode(),
                        I18n.pick(lang, c.getName(), fallback(c.getNameRu(), c.getName()), fallback(c.getNameEn(), c.getName())),
                        c.getName(), c.getNameRu(), c.getNameEn()))
                .toList();
    }

    private static String fallback(String value, String other) {
        return value == null || value.isBlank() ? other : value;
    }

    // ===================== BEMOR =====================

    /** O'zi va oila a'zolarining yozuvlari. */
    @Transactional(readOnly = true)
    public List<RecordResponse> myRecords(Long patientId) {
        return recordRepository.findDetailedByPatientId(patientId).stream().map(this::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public byte[] pdfForPatient(Long patientId, Long appointmentId) {
        RecordResponse record = existingRecord(appointmentId);
        if (!record.patientId().equals(patientId)) {
            throw new NotFoundException("Tibbiy yozuv topilmadi"); // boshqaning yozuvi borligini ham oshkor qilmaymiz
        }
        return pdfService.build(record);
    }

    // ===================== yordamchi =====================

    private RecordResponse toResponse(MedicalRecord r) {
        return RecordResponse.from(r, LocalDateTime.now(clock), props.record().freeEditHours());
    }

    private boolean isLocked(MedicalRecord r) {
        return LocalDateTime.now(clock).isAfter(r.getCreatedAt().plusHours(props.record().freeEditHours()));
    }

    private RecordResponse existingRecord(Long appointmentId) {
        return recordRepository.findDetailedByAppointmentId(appointmentId)
                .map(this::toResponse)
                .orElseThrow(() -> new NotFoundException("Tibbiy yozuv topilmadi"));
    }

    private String snapshot(MedicalRecord r) {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("complaints", r.getComplaints());
        data.put("diagnosis", r.getDiagnosis());
        data.put("icd10Code", r.getIcd10Code());
        data.put("recommendations", r.getRecommendations());
        data.put("items", r.getItems().stream()
                .map(i -> new RecordResponse.Item(i.getDrugName(), i.getDosage(), i.getFrequency(), i.getDuration(), i.getNote(),
                        i.getTimesPerDay(), i.getDays()))
                .toList());
        try {
            return objectMapper.writeValueAsString(data);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Tibbiy yozuv nusxasini saqlab bo'lmadi", e);
        }
    }

    private static boolean sameContent(MedicalRecord r, RecordRequest req) {
        List<RecordResponse.Item> current = r.getItems().stream()
                .map(i -> new RecordResponse.Item(i.getDrugName(), i.getDosage(), i.getFrequency(), i.getDuration(), i.getNote(),
                        i.getTimesPerDay(), i.getDays()))
                .toList();
        List<RecordResponse.Item> incoming = req.items().stream()
                .map(i -> new RecordResponse.Item(i.drugName().trim(), blankToNull(i.dosage()), blankToNull(i.frequency()),
                        blankToNull(i.duration()), blankToNull(i.note()), i.timesPerDay(), i.days()))
                .toList();
        return Objects.equals(r.getComplaints(), blankToNull(req.complaints()))
                && Objects.equals(r.getDiagnosis(), req.diagnosis().trim())
                && Objects.equals(r.getIcd10Code(), blankToNull(req.icd10Code()))
                && Objects.equals(r.getRecommendations(), blankToNull(req.recommendations()))
                && current.equals(incoming);
    }

    /** Yozuvni qabul boshlangandan keyin to'ldirish mumkin: bemor kelgan, vaqti kelgan yoki qabul o'tkazilgan. */
    private void assertVisitHappened(Appointment a) {
        if (a.getStatus() == AppointmentStatus.COMPLETED) return;
        boolean started = a.getCheckedInAt() != null || !a.getStartAt().isAfter(LocalDateTime.now(clock));
        if (!a.getStatus().isActive() || !started) {
            throw new BadRequestException("Tibbiy kartani qabul boshlanganidan keyin to'ldirish mumkin");
        }
    }

    private Appointment doctorsAppointment(Long doctorUserId, Long appointmentId) {
        Doctor doctor = doctorByUser(doctorUserId);
        return appointmentRepository.findWithDetailsById(appointmentId)
                .filter(a -> a.getDoctor().getId().equals(doctor.getId()))
                .orElseThrow(() -> new NotFoundException("Qabul topilmadi"));
    }

    private Doctor doctorByUser(Long userId) {
        return doctorRepository.findByUserId(userId)
                .orElseThrow(() -> new NotFoundException("Shifokor profili topilmadi"));
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
