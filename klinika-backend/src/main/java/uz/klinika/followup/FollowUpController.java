package uz.klinika.followup;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import uz.klinika.security.CurrentUser;

import java.util.List;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class FollowUpController {

    private final FollowUpService followUpService;

    @PutMapping("/doctor/appointments/{appointmentId}/follow-up")
    public FollowUpResponse set(@AuthenticationPrincipal CurrentUser current, @PathVariable Long appointmentId,
                                @Valid @RequestBody FollowUpRequest req) {
        return followUpService.set(current.id(), appointmentId, req);
    }

    @DeleteMapping("/doctor/appointments/{appointmentId}/follow-up")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void remove(@AuthenticationPrincipal CurrentUser current, @PathVariable Long appointmentId) {
        followUpService.remove(current.id(), appointmentId);
    }

    @GetMapping("/doctor/follow-ups")
    public List<FollowUpResponse> forDoctor(@AuthenticationPrincipal CurrentUser current) {
        return followUpService.forDoctor(current.id());
    }

    @GetMapping("/appointments/follow-ups")
    public List<FollowUpResponse> mine(@AuthenticationPrincipal CurrentUser current) {
        return followUpService.forPatient(current.id());
    }
}
