package uz.klinika.health;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import uz.klinika.security.CurrentUser;

@RestController
@RequiredArgsConstructor
public class HealthController {

    private final HealthProfileService service;

    @GetMapping("/api/appointments/health-profile")
    public HealthDtos.Response mine(@AuthenticationPrincipal CurrentUser current,
                                    @RequestParam(required = false) Long familyMemberId) {
        return service.get(current.id(), familyMemberId);
    }

    @PutMapping("/api/appointments/health-profile")
    public HealthDtos.Response saveMine(@AuthenticationPrincipal CurrentUser current,
                                        @RequestParam(required = false) Long familyMemberId,
                                        @Valid @RequestBody HealthDtos.Request req) {
        return service.save(current.id(), familyMemberId, current.id(), req);
    }

    @GetMapping("/api/doctor/patients/{patientId}/health-profile")
    public HealthDtos.Response forDoctor(@AuthenticationPrincipal CurrentUser current, @PathVariable Long patientId,
                                         @RequestParam(required = false) Long familyMemberId) {
        return service.getForDoctor(current.id(), patientId, familyMemberId);
    }

    @PutMapping("/api/doctor/patients/{patientId}/health-profile")
    public HealthDtos.Response saveForDoctor(@AuthenticationPrincipal CurrentUser current, @PathVariable Long patientId,
                                             @RequestParam(required = false) Long familyMemberId,
                                             @Valid @RequestBody HealthDtos.Request req) {
        return service.saveForDoctor(current.id(), patientId, familyMemberId, req);
    }
}
