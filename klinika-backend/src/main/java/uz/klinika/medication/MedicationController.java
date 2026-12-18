package uz.klinika.medication;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import java.time.LocalDate;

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

    /** 16.10: dozani "ichdim" deb belgilash yoki belgini olib tashlash. */
    public record IntakeRequest(@NotNull LocalDate date, @NotNull @Pattern(regexp = "\\d{2}:\\d{2}") String time,
                                boolean taken) {
    }

    @PutMapping("/{id}/intakes")
    public MedicationResponse intake(@AuthenticationPrincipal CurrentUser current, @PathVariable Long id,
                                     @Valid @RequestBody IntakeRequest req) {
        return service.markIntake(current.id(), id, req.date(), req.time(), req.taken());
    }
}
