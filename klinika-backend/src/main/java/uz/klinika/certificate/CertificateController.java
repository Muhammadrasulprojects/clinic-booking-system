package uz.klinika.certificate;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import uz.klinika.security.CurrentUser;

import java.util.List;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class CertificateController {

    private final CertificateService service;

    // ---------- Shifokor ----------

    @PostMapping("/doctor/appointments/{appointmentId}/certificates")
    @ResponseStatus(HttpStatus.CREATED)
    public CertificateDtos.Response issue(@AuthenticationPrincipal CurrentUser current, @PathVariable Long appointmentId,
                                          @Valid @RequestBody CertificateDtos.IssueRequest req) {
        return service.issue(current.id(), appointmentId, req);
    }

    @GetMapping("/doctor/appointments/{appointmentId}/certificates")
    public List<CertificateDtos.Response> forAppointment(@AuthenticationPrincipal CurrentUser current,
                                                         @PathVariable Long appointmentId) {
        return service.forAppointment(current.id(), appointmentId);
    }

    @GetMapping("/doctor/certificates/{id}/pdf")
    public ResponseEntity<byte[]> doctorPdf(@AuthenticationPrincipal CurrentUser current, @PathVariable Long id) {
        return pdf(service.pdfForDoctor(current.id(), id), id);
    }

    @PostMapping("/doctor/certificates/{id}/revoke")
    public CertificateDtos.Response revoke(@AuthenticationPrincipal CurrentUser current, @PathVariable Long id,
                                           @Valid @RequestBody CertificateDtos.RevokeRequest req) {
        return service.revokeByDoctor(current.id(), id, req.reason());
    }

    @PostMapping("/admin/certificates/{id}/revoke")
    public CertificateDtos.Response adminRevoke(@PathVariable Long id, @Valid @RequestBody CertificateDtos.RevokeRequest req) {
        return service.revokeByAdmin(id, req.reason());
    }

    /** 16.11: admin ro'yxati (qidiruv, holat bo'yicha filtr) va PDF. */
    @GetMapping("/admin/certificates")
    public uz.klinika.common.PageResponse<CertificateDtos.AdminRow> adminList(
            @RequestParam(required = false) String q, @RequestParam(required = false) String state,
            @RequestParam(defaultValue = "0") int page) {
        return service.adminSearch(q, state, page);
    }

    @GetMapping("/admin/certificates/{id}/pdf")
    public ResponseEntity<byte[]> adminPdf(@PathVariable Long id) {
        return pdf(service.pdfForAdmin(id), id);
    }

    // ---------- Bemor ----------

    @GetMapping("/appointments/certificates")
    public List<CertificateDtos.Response> mine(@AuthenticationPrincipal CurrentUser current) {
        return service.mine(current.id());
    }

    @GetMapping("/appointments/certificates/{id}/pdf")
    public ResponseEntity<byte[]> patientPdf(@AuthenticationPrincipal CurrentUser current, @PathVariable Long id) {
        return pdf(service.pdfForPatient(current.id(), id), id);
    }

    // ---------- Ommaviy tekshiruv (QR) ----------

    @GetMapping("/verify/{token}")
    public CertificateDtos.Verification verify(@PathVariable String token) {
        return service.verify(token);
    }

    private static ResponseEntity<byte[]> pdf(byte[] bytes, Long id) {
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename("malumotnoma-" + id + ".pdf").build().toString())
                .body(bytes);
    }
}
