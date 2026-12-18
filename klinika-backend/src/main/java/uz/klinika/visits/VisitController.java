package uz.klinika.visits;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import uz.klinika.security.CurrentUser;

/**
 * Sayt tashriflari (16.12). POST ochiq (mehmon ham sanaladi), statistika — admin yoki "Hisobot" ruxsati.
 * Javob doim 204: sahifa hech qachon shu so'rovni kutmaydi va xatoni ko'rmaydi.
 */
@RestController
@RequiredArgsConstructor
public class VisitController {

    private final VisitService service;

    public record VisitRequest(@Size(max = 64) String vid, @Size(max = 300) String path, @Size(max = 500) String ref) {
    }

    @PostMapping("/api/visits")
    public ResponseEntity<Void> record(@AuthenticationPrincipal CurrentUser current, @jakarta.validation.Valid @RequestBody VisitRequest req,
                                       HttpServletRequest http) {
        // "Kuzatmang" (Do Not Track / GPC) yoqilgan brauzer sanalmaydi
        if ("1".equals(http.getHeader("DNT")) || "1".equals(http.getHeader("Sec-GPC"))) return ResponseEntity.noContent().build();
        service.record(req.vid(), req.path(), req.ref(), http.getHeader(HttpHeaders.USER_AGENT),
                current == null ? "GUEST" : current.role().name());
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/api/admin/visits")
    public VisitService.Stats stats(@RequestParam(defaultValue = "30") int days) {
        return service.stats(days);
    }
}
