package uz.klinika.referral;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import uz.klinika.security.CurrentUser;

import java.util.List;

@RestController
@RequiredArgsConstructor
public class ReferralController {

    private final ReferralService service;

    @PostMapping("/api/doctor/appointments/{appointmentId}/referrals")
    @ResponseStatus(HttpStatus.CREATED)
    public ReferralDtos.Response create(@AuthenticationPrincipal CurrentUser current, @PathVariable Long appointmentId,
                                        @Valid @RequestBody ReferralDtos.CreateRequest req) {
        return service.create(current.id(), appointmentId, req);
    }

    @GetMapping("/api/doctor/appointments/{appointmentId}/referrals")
    public List<ReferralDtos.Response> forAppointment(@AuthenticationPrincipal CurrentUser current, @PathVariable Long appointmentId) {
        return service.forAppointment(current.id(), appointmentId);
    }

    @DeleteMapping("/api/doctor/referrals/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void cancel(@AuthenticationPrincipal CurrentUser current, @PathVariable Long id) {
        service.cancel(current.id(), id);
    }

    @GetMapping("/api/appointments/referrals")
    public List<ReferralDtos.Response> mine(@AuthenticationPrincipal CurrentUser current) {
        return service.mine(current.id());
    }

    @GetMapping("/api/reception/referrals")
    public List<ReferralDtos.Response> openForReception() {
        return service.openForReception();
    }
}
