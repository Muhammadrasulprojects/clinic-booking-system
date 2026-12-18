package uz.klinika.orders;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import uz.klinika.security.CurrentUser;

import java.util.List;

/**
 * Shifokor: /api/doctor/** (DOCTOR). Bemor: /api/appointments/** (PATIENT). Laborant: /api/lab/** (LABORANT).
 * Rollarni SecurityConfig tekshiradi.
 */
@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class OrderController {

    private final OrderService orderService;

    // ---- shifokor ----

    @PostMapping("/doctor/appointments/{appointmentId}/orders")
    @ResponseStatus(HttpStatus.CREATED)
    public OrderResponse create(@AuthenticationPrincipal CurrentUser current, @PathVariable Long appointmentId,
                                @Valid @RequestBody OrderRequest req) {
        return orderService.create(current.id(), appointmentId, req);
    }

    @GetMapping("/doctor/appointments/{appointmentId}/orders")
    public List<OrderResponse> forAppointment(@AuthenticationPrincipal CurrentUser current,
                                              @PathVariable Long appointmentId) {
        return orderService.forAppointment(current.id(), appointmentId);
    }

    @PatchMapping("/doctor/orders/{id}/cancel")
    public OrderResponse cancel(@AuthenticationPrincipal CurrentUser current, @PathVariable Long id) {
        return orderService.cancel(current.id(), id);
    }

    // ---- bemor ----

    @GetMapping("/appointments/orders")
    public List<OrderResponse> mine(@AuthenticationPrincipal CurrentUser current) {
        return orderService.mine(current.id());
    }

    // ---- laborant ----

    @GetMapping("/lab/orders")
    public List<OrderResponse> queue() {
        return orderService.labQueue();
    }

    @GetMapping("/lab/orders/done")
    public List<OrderResponse> done() {
        return orderService.labDone();
    }

    @GetMapping("/lab/orders/cancelled")
    public List<OrderResponse> cancelled() {
        return orderService.labCancelled();
    }

    /** 16.11: laborant buyurtmani sababi bilan bekor qiladi. Body: {"reason": "..."} */
    @PostMapping("/lab/orders/{id}/cancel")
    public OrderResponse labCancel(@AuthenticationPrincipal CurrentUser current, @PathVariable Long id,
                                   @Valid @RequestBody CancelRequest req) {
        return orderService.labCancel(current.id(), id, req.reason());
    }

    public record CancelRequest(@jakarta.validation.constraints.NotBlank @jakarta.validation.constraints.Size(max = 300) String reason) {
    }

    @PatchMapping("/lab/orders/{id}/start")
    public OrderResponse start(@AuthenticationPrincipal CurrentUser current, @PathVariable Long id) {
        return orderService.start(current.id(), id);
    }

    @PostMapping(value = "/lab/orders/{id}/result", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public OrderResponse result(@AuthenticationPrincipal CurrentUser current, @PathVariable Long id,
                                @RequestParam String title, @RequestParam("file") MultipartFile file,
                                @RequestParam(defaultValue = "true") boolean finish) {
        return orderService.uploadResult(current.id(), id, title, file, finish);
    }
}
