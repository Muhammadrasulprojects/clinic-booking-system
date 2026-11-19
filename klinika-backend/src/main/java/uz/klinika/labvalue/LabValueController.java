package uz.klinika.labvalue;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import uz.klinika.orders.OrderResponse;
import uz.klinika.security.CurrentUser;

import java.util.List;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class LabValueController {

    private final LabValueService service;

    /** Laborant: ko'rsatkichlarni kiritadi (avvalgilari almashtiriladi). finish=true bo'lsa buyurtma yopiladi. */
    @PostMapping("/lab/orders/{id}/values")
    @ResponseStatus(HttpStatus.CREATED)
    public OrderResponse save(@AuthenticationPrincipal CurrentUser current, @PathVariable Long id,
                              @Valid @RequestBody LabValueDtos.SaveRequest req) {
        return service.save(current.id(), id, req);
    }

    @GetMapping("/lab/orders/{id}/values")
    public List<LabValueDtos.Response> forOrder(@PathVariable Long id) {
        return service.forOrder(id);
    }

    @GetMapping("/appointments/lab-values")
    public List<LabValueDtos.Response> mine(@AuthenticationPrincipal CurrentUser current) {
        return service.mine(current.id());
    }

    @GetMapping("/doctor/patients/{patientId}/lab-values")
    public List<LabValueDtos.Response> forDoctor(@AuthenticationPrincipal CurrentUser current,
                                                 @PathVariable Long patientId,
                                                 @RequestParam(required = false) Long memberId) {
        return service.forDoctor(current.id(), patientId, memberId);
    }
}
