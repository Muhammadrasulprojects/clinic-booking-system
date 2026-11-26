package uz.klinika.portal;

import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import uz.klinika.common.BadRequestException;
import uz.klinika.security.CurrentUser;

import java.time.LocalDate;

@RestController
@RequiredArgsConstructor
public class MedicalSummaryController {

    private final MedicalSummaryService service;

    /** Bemor: /api/appointments/medical-summary.pdf?familyMemberId=3&from=2026-01-01&attachments=true */
    @GetMapping("/api/appointments/medical-summary.pdf")
    public ResponseEntity<byte[]> summary(@AuthenticationPrincipal CurrentUser current,
                                          @RequestParam(required = false) Long familyMemberId,
                                          @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                          @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
                                          @RequestParam(defaultValue = "true") boolean attachments) {
        if (from != null && to != null && from.isAfter(to)) {
            throw new BadRequestException("Boshlanish sanasi tugash sanasidan keyin bo'lmasin");
        }
        byte[] body = service.build(current.id(), familyMemberId, from, to, attachments);
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename("baxamed-tibbiy-kochirma.pdf").build().toString())
                .header(HttpHeaders.CACHE_CONTROL, "no-store") // tibbiy hujjat brauzer keshida qolmasin
                .body(body);
    }
}
