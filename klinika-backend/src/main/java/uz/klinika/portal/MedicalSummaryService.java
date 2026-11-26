package uz.klinika.portal;

import com.lowagie.text.Document;
import com.lowagie.text.pdf.PdfCopy;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import uz.klinika.audit.AuditAction;
import uz.klinika.audit.AuditService;
import uz.klinika.certificate.CertificateDtos;
import uz.klinika.certificate.CertificateService;
import uz.klinika.common.I18n;
import uz.klinika.common.NotFoundException;
import uz.klinika.family.FamilyService;
import uz.klinika.health.HealthDtos;
import uz.klinika.health.HealthProfileService;
import uz.klinika.lab.LabFile;
import uz.klinika.lab.LabResultResponse;
import uz.klinika.lab.LabResultService;
import uz.klinika.labvalue.LabValueDtos;
import uz.klinika.labvalue.LabValueService;
import uz.klinika.medication.MedicationPlanService;
import uz.klinika.medication.MedicationResponse;
import uz.klinika.record.RecordResponse;
import uz.klinika.record.RecordService;
import uz.klinika.user.User;
import uz.klinika.user.UserRepository;

import java.io.ByteArrayOutputStream;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

/**
 * "Tibbiy ko'chirma": bemorning (yoki oila a'zosining) barcha tibbiy ma'lumoti bitta PDF'da —
 * sog'liq profili, tashriflar (tashxis, retsept, tavsiyalar), tahlil ko'rsatkichlari, dorilar, ma'lumotnomalar.
 * Xohlasa, yuklangan tahlil fayllari (PDF va rasmlar) ham oxiriga qo'shiladi.
 * Boshqa klinikaga borganda yoki xorijda davolanganda bitta faylni ko'rsatish kifoya.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class MedicalSummaryService {

    /** Juda katta ilovalar PDF'ni ko'tarib bo'lmas qilmasin. */
    static final long MAX_ATTACHMENTS_BYTES = 25L * 1024 * 1024;

    private final RecordService recordService;
    private final LabValueService labValueService;
    private final LabResultService labResultService;
    private final MedicationPlanService medicationPlanService;
    private final CertificateService certificateService;
    private final HealthProfileService healthProfileService;
    private final FamilyService familyService;
    private final UserRepository userRepository;
    private final AuditService auditService;
    private final MedicalSummaryPdf renderer;

    /** memberId: null = akkaunt egasi; from/to: tashriflar va tahlillar davri (ixtiyoriy). */
    @Transactional
    public byte[] build(Long patientId, Long memberId, LocalDate from, LocalDate to, boolean attachments) {
        User owner = userRepository.findById(patientId).orElseThrow(() -> new NotFoundException("Foydalanuvchi topilmadi"));
        String personName = memberId == null ? owner.getFullName() : familyService.getOwned(patientId, memberId).getFullName();
        String lang = I18n.lang();

        HealthDtos.Response health = healthProfileService.get(patientId, memberId);
        List<RecordResponse> records = recordService.myRecords(patientId).stream()
                .filter(r -> Objects.equals(r.familyMemberId(), memberId))
                .filter(r -> inRange(r.visitAt(), from, to))
                .toList();
        List<LabValueDtos.Response> values = labValueService.mine(patientId).stream()
                .filter(v -> Objects.equals(v.familyMemberId(), memberId))
                .filter(v -> inRange(v.measuredAt(), from, to))
                .toList();
        List<MedicationResponse> medications = medicationPlanService.forPatient(patientId).stream()
                .filter(m -> personName.equals(m.personName()))
                .toList();
        List<CertificateDtos.Response> certificates = certificateService.mine(patientId).stream()
                .filter(c -> personName.equals(c.personName()))
                .filter(c -> inRange(c.issuedAt(), from, to))
                .toList();
        List<LabResultResponse> files = labResultService.mine(patientId).stream()
                .filter(f -> Objects.equals(f.familyMemberId(), memberId))
                .filter(f -> inRange(f.createdAt(), from, to))
                .toList();

        byte[] summary = renderer.render(lang, new MedicalSummaryData(personName, health, records, values, medications,
                certificates, files, from, to, attachments));
        byte[] result = attachments && !files.isEmpty() ? withAttachments(patientId, summary, files) : summary;
        auditService.log(AuditAction.RECORD_PDF_DOWNLOADED, "medical-summary", memberId,
                "Tibbiy ko'chirma: " + records.size() + " tashrif, " + files.size() + " fayl");
        return result;
    }

    /** Ko'chirma + yuklangan PDF sahifalari va rasmlar (har biri alohida sahifada). */
    private byte[] withAttachments(Long patientId, byte[] summary, List<LabResultResponse> files) {
        try {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            Document document = new Document();
            PdfCopy copy = new PdfCopy(document, out);
            document.open();
            PdfMerge.append(copy, summary);
            long total = 0;
            for (LabResultResponse f : files) {
                if (total + f.sizeBytes() > MAX_ATTACHMENTS_BYTES) {
                    log.info("Ko'chirma: {} fayli hajm chegarasi tufayli qo'shilmadi", f.id());
                    continue;
                }
                String type = f.contentType() == null ? "" : f.contentType().toLowerCase(Locale.ROOT);
                if (!type.equals("application/pdf") && !type.equals("image/png") && !type.equals("image/jpeg")) continue;
                try {
                    LabFile file = labResultService.downloadMine(patientId, f.id());
                    PdfMerge.append(copy, type.equals("application/pdf") ? file.data() : PdfMerge.imagePage(file.data()));
                    total += f.sizeBytes();
                } catch (Exception e) {
                    // Shifrlangan yoki buzilgan fayl butun ko'chirmani buzmasin
                    log.warn("Ko'chirmaga fayl qo'shilmadi ({}): {}", f.id(), e.getMessage());
                }
            }
            document.close();
            return out.toByteArray();
        } catch (Exception e) {
            log.warn("Ilovalar qo'shilmadi: {}", e.getMessage());
            return summary;
        }
    }

    private static boolean inRange(LocalDateTime at, LocalDate from, LocalDate to) {
        if (at == null) return true;
        LocalDate day = at.toLocalDate();
        return (from == null || !day.isBefore(from)) && (to == null || !day.isAfter(to));
    }
}
