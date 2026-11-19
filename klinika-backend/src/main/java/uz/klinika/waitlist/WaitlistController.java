package uz.klinika.waitlist;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import uz.klinika.security.CurrentUser;

import java.util.List;

/** /api/appointments/** faqat bemor uchun (SecurityConfig). */
@RestController
@RequestMapping("/api/appointments/waitlist")
@RequiredArgsConstructor
public class WaitlistController {

    private final WaitlistService waitlistService;

    @GetMapping
    public List<WaitlistResponse> mine(@AuthenticationPrincipal CurrentUser current) {
        return waitlistService.mine(current.id());
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public WaitlistResponse join(@AuthenticationPrincipal CurrentUser current, @Valid @RequestBody WaitlistRequest req) {
        return waitlistService.join(current.id(), req);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void leave(@AuthenticationPrincipal CurrentUser current, @PathVariable Long id) {
        waitlistService.leave(current.id(), id);
    }
}
