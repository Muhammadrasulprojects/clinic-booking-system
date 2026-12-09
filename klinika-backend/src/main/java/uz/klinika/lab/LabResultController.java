package uz.klinika.lab;

import lombok.RequiredArgsConstructor;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import uz.klinika.security.CurrentUser;

import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * Tahlil natijalari. Rollar manzil bo'yicha (SecurityConfig): /api/doctor/** shifokor,
 * /api/reception/** registrator va admin (faqat yuklash), /api/appointments/** bemor.
 */
@RestController
@RequiredArgsConstructor
public class LabResultController {

    private final LabResultService labService;

    // ---------- Shifokor ----------

    @PostMapping(value = "/api/doctor/appointments/{id}/lab-results", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public LabResultResponse doctorUpload(@AuthenticationPrincipal CurrentUser current, @PathVariable Long id,
                                          @RequestParam String title, @RequestParam MultipartFile file) {
        return labService.uploadByDoctor(current.id(), id, title, file);
    }

    @GetMapping("/api/doctor/patients/{patientId}/lab-results")
    public List<LabResultResponse> doctorList(@AuthenticationPrincipal CurrentUser current,
                                              @PathVariable Long patientId,
                                              @RequestParam(required = false) Long memberId) {
        return labService.listForDoctor(current.id(), patientId, memberId);
    }

    @GetMapping("/api/doctor/lab-results/{id}/file")
    public ResponseEntity<byte[]> doctorDownload(@AuthenticationPrincipal CurrentUser current, @PathVariable Long id) {
        return file(labService.downloadForDoctor(current.id(), id));
    }

    /** Bemor kartasidan (barcha xodimlar): /api/staff/** SecurityConfig'da xodim rollari bilan cheklangan. */
    @GetMapping("/api/staff/lab-results/{id}/file")
    public ResponseEntity<byte[]> staffDownload(@PathVariable Long id) {
        return file(labService.downloadForStaff(id));
    }

    @DeleteMapping("/api/doctor/lab-results/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void doctorDelete(@AuthenticationPrincipal CurrentUser current, @PathVariable Long id) {
        labService.deleteByDoctor(current.id(), id);
    }

    // ---------- Registratura: faqat yuklash ----------

    @PostMapping(value = "/api/reception/appointments/{id}/lab-results", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public LabResultResponse staffUpload(@AuthenticationPrincipal CurrentUser current, @PathVariable Long id,
                                         @RequestParam String title, @RequestParam MultipartFile file) {
        return labService.uploadByStaff(current.id(), id, title, file);
    }

    // ---------- Bemor ----------

    @GetMapping("/api/appointments/lab-results")
    public List<LabResultResponse> mine(@AuthenticationPrincipal CurrentUser current) {
        return labService.mine(current.id());
    }

    @GetMapping("/api/appointments/lab-results/{id}/file")
    public ResponseEntity<byte[]> myDownload(@AuthenticationPrincipal CurrentUser current, @PathVariable Long id) {
        return file(labService.downloadMine(current.id(), id));
    }

    private static ResponseEntity<byte[]> file(LabFile f) {
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(f.contentType()))
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename(f.fileName(), StandardCharsets.UTF_8).build().toString())
                .header(HttpHeaders.CACHE_CONTROL, "no-store")       // tibbiy hujjat brauzer keshida qolmasin
                .header("X-Content-Type-Options", "nosniff")         // brauzer fayl turini o'zicha "taxmin" qilmasin
                .body(f.data());
    }
}
