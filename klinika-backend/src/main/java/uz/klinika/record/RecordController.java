package uz.klinika.record;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import uz.klinika.security.CurrentUser;

import java.util.List;

/**
 * Tibbiy karta. Rollar manzil bo'yicha tekshiriladi (SecurityConfig):
 * /api/doctor/** faqat shifokor, /api/appointments/** faqat bemor. Admin uchun manzil ataylab yo'q.
 */
@RestController
@RequiredArgsConstructor
public class RecordController {

    private final RecordService recordService;

    // ---------- Shifokor ----------

    @GetMapping("/api/doctor/appointments/{id}/record")
    public RecordResponse get(@AuthenticationPrincipal CurrentUser current, @PathVariable Long id) {
        return recordService.getForDoctor(current.id(), id);
    }

    @PutMapping("/api/doctor/appointments/{id}/record")
    public RecordResponse save(@AuthenticationPrincipal CurrentUser current, @PathVariable Long id,
                               @Valid @RequestBody RecordRequest req) {
        return recordService.save(current.id(), id, req);
    }

    @GetMapping("/api/doctor/appointments/{id}/record/pdf")
    public ResponseEntity<byte[]> doctorPdf(@AuthenticationPrincipal CurrentUser current, @PathVariable Long id) {
        return pdf(recordService.pdfForDoctor(current.id(), id), id);
    }

    @GetMapping("/api/doctor/patients/{patientId}/records")
    public List<RecordResponse> patientRecords(@AuthenticationPrincipal CurrentUser current,
                                               @PathVariable Long patientId,
                                               @RequestParam(required = false) Long memberId) {
        return recordService.patientRecordsForDoctor(current.id(), patientId, memberId);
    }

    /** Yopilgan kartaga kiritilgan tuzatishlar, eski holatlari bilan. */
    @GetMapping("/api/doctor/appointments/{id}/record/revisions")
    public List<RevisionResponse> revisions(@AuthenticationPrincipal CurrentUser current, @PathVariable Long id) {
        return recordService.revisions(current.id(), id);
    }

    /** Tashxis kodini qidirish: /api/doctor/icd10?q=gipert */
    @GetMapping("/api/doctor/icd10")
    public List<Icd10Response> icd10(@RequestParam(required = false) String q) {
        return recordService.searchIcd10(q);
    }

    // ---------- Bemor ----------

    @GetMapping("/api/appointments/records")
    public List<RecordResponse> myRecords(@AuthenticationPrincipal CurrentUser current) {
        return recordService.myRecords(current.id());
    }

    @GetMapping("/api/appointments/{id}/record/pdf")
    public ResponseEntity<byte[]> patientPdf(@AuthenticationPrincipal CurrentUser current, @PathVariable Long id) {
        return pdf(recordService.pdfForPatient(current.id(), id), id);
    }

    private static ResponseEntity<byte[]> pdf(byte[] body, Long appointmentId) {
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.inline().filename("baxamed-retsept-" + appointmentId + ".pdf").build().toString())
                .header(HttpHeaders.CACHE_CONTROL, "no-store") // tibbiy hujjat brauzer keshida qolmasin
                .body(body);
    }
}
