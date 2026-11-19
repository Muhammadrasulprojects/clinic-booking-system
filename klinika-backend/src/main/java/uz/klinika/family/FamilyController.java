package uz.klinika.family;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import uz.klinika.security.CurrentUser;

import java.util.List;

@RestController
@RequestMapping("/api/me/family")
@PreAuthorize("hasRole('PATIENT')")
@RequiredArgsConstructor
public class FamilyController {

    private final FamilyService familyService;

    @GetMapping
    public List<FamilyMemberResponse> list(@AuthenticationPrincipal CurrentUser current) {
        return familyService.list(current.id());
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public FamilyMemberResponse create(@AuthenticationPrincipal CurrentUser current,
                                       @Valid @RequestBody FamilyMemberRequest req) {
        return familyService.create(current.id(), req);
    }

    @PutMapping("/{id}")
    public FamilyMemberResponse update(@AuthenticationPrincipal CurrentUser current, @PathVariable Long id,
                                       @Valid @RequestBody FamilyMemberRequest req) {
        return familyService.update(current.id(), id, req);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@AuthenticationPrincipal CurrentUser current, @PathVariable Long id) {
        familyService.delete(current.id(), id);
    }
}
