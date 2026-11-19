package uz.klinika.nps;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import uz.klinika.security.CurrentUser;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class NpsController {

    private final NpsService service;

    @GetMapping("/appointments/surveys")
    public List<NpsDtos.Pending> pending(@AuthenticationPrincipal CurrentUser current) {
        return service.pending(current.id());
    }

    @PostMapping("/appointments/{id}/survey")
    @ResponseStatus(HttpStatus.CREATED)
    public void submit(@AuthenticationPrincipal CurrentUser current, @PathVariable Long id,
                       @Valid @RequestBody NpsDtos.SubmitRequest req) {
        service.submit(current.id(), id, req);
    }

    @GetMapping("/admin/nps")
    public NpsDtos.Summary admin(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return service.adminSummary(from, to);
    }

    @GetMapping("/doctor/nps")
    public NpsDtos.Summary doctor(@AuthenticationPrincipal CurrentUser current,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return service.doctorSummary(current.id(), from, to);
    }
}
