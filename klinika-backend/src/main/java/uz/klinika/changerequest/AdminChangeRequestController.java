package uz.klinika.changerequest;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import uz.klinika.security.CurrentUser;

import java.util.List;

/** Admin shifokorlarning jadval/ta'til so'rovlarini ko'rib chiqadi. */
@RestController
@RequestMapping("/api/admin/requests")
@RequiredArgsConstructor
public class AdminChangeRequestController {

    private final ChangeRequestService service;

    @GetMapping
    public List<ChangeRequestDtos.Response> list(@RequestParam(required = false) RequestStatus status) {
        return service.list(status);
    }

    @GetMapping("/count")
    public ChangeRequestDtos.Count count() {
        return service.pendingCount();
    }

    @PostMapping("/{id}/approve")
    public ChangeRequestDtos.Response approve(@AuthenticationPrincipal CurrentUser current, @PathVariable Long id,
                                              @Valid @RequestBody(required = false) ChangeRequestDtos.Decision decision) {
        return service.approve(current.id(), id, decision != null ? decision : new ChangeRequestDtos.Decision(false, null));
    }

    @PostMapping("/{id}/reject")
    public ChangeRequestDtos.Response reject(@AuthenticationPrincipal CurrentUser current, @PathVariable Long id,
                                             @Valid @RequestBody ChangeRequestDtos.Rejection rejection) {
        return service.reject(current.id(), id, rejection);
    }
}
