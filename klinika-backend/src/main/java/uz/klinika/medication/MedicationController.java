package uz.klinika.medication;

import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import uz.klinika.security.CurrentUser;

import java.util.List;

@RestController
@RequestMapping("/api/appointments/medications")
@RequiredArgsConstructor
public class MedicationController {

    private final MedicationPlanService service;

    @GetMapping
    public List<MedicationResponse> mine(@AuthenticationPrincipal CurrentUser current) {
        return service.forPatient(current.id());
    }

    @PatchMapping("/{id}")
    public MedicationResponse toggle(@AuthenticationPrincipal CurrentUser current, @PathVariable Long id,
                                     @RequestParam boolean enabled) {
        return service.setEnabled(current.id(), id, enabled);
    }
}
