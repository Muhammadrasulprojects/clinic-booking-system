package uz.klinika.template;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import uz.klinika.security.CurrentUser;

import java.util.List;

@RestController
@RequestMapping("/api/doctor/templates")
@RequiredArgsConstructor
public class TemplateController {

    private final TemplateService service;

    @GetMapping
    public List<TemplateResponse> list(@AuthenticationPrincipal CurrentUser current) {
        return service.list(current.id());
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public TemplateResponse create(@AuthenticationPrincipal CurrentUser current, @Valid @RequestBody TemplateRequest req) {
        return service.create(current.id(), req);
    }

    @PutMapping("/{id}")
    public TemplateResponse update(@AuthenticationPrincipal CurrentUser current, @PathVariable Long id,
                                   @Valid @RequestBody TemplateRequest req) {
        return service.update(current.id(), id, req);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@AuthenticationPrincipal CurrentUser current, @PathVariable Long id) {
        service.delete(current.id(), id);
    }
}
