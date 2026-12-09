package uz.klinika.errorlog;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * POST /api/errors: brauzer o'zidagi xatoni yuboradi (kirmagan mehmon ham; SecurityConfig'da ochiq,
 * umumiy so'rov cheklovi amal qiladi). /api/admin/errors/**: faqat admin.
 */
@RestController
@RequiredArgsConstructor
public class ErrorLogController {

    private final ErrorLogService service;

    public record ClientErrorRequest(
            @NotBlank @Size(max = 2000) String message,
            @Size(max = 20000) String stack,
            @Size(max = 500) String path,
            @Size(max = 20) String version) {
    }

    @PostMapping("/api/errors")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void report(@Valid @RequestBody ClientErrorRequest req, HttpServletRequest http) {
        service.client(req.message(), req.stack(), req.path(), http.getHeader("User-Agent"), req.version());
    }

    @GetMapping("/api/admin/errors")
    public List<ErrorEventResponse> list(@RequestParam(defaultValue = "false") boolean resolved) {
        return service.list(resolved);
    }

    @GetMapping("/api/admin/errors/count")
    public Map<String, Long> count() {
        return Map.of("open", service.openCount());
    }

    @PostMapping("/api/admin/errors/{id}/resolve")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void resolve(@PathVariable Long id) {
        service.resolve(id);
    }

    @PostMapping("/api/admin/errors/resolve-all")
    public Map<String, Integer> resolveAll() {
        return Map.of("resolved", service.resolveAll());
    }
}
