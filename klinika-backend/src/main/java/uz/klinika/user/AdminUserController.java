package uz.klinika.user;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import uz.klinika.common.PageResponse;
import uz.klinika.security.CurrentUser;

import java.util.List;

@RestController
@RequestMapping("/api/admin/users")
@RequiredArgsConstructor
public class AdminUserController {

    private final AdminUserService adminUserService;

    /** Masalan: /api/admin/users?role=RECEPTIONIST&q=ali */
    @GetMapping
    public PageResponse<AdminUserResponse> list(@RequestParam(required = false) Role role,
                                                @RequestParam(required = false) String q,
                                                @RequestParam(defaultValue = "0") int page,
                                                @RequestParam(defaultValue = "20") int size) {
        return adminUserService.search(role, q, page, size);
    }

    @PostMapping("/receptionists")
    @ResponseStatus(HttpStatus.CREATED)
    public AdminUserResponse createReceptionist(@Valid @RequestBody CreateStaffRequest req) {
        return adminUserService.createReceptionist(req);
    }

    @PostMapping("/laborants")
    @ResponseStatus(HttpStatus.CREATED)
    public AdminUserResponse createLaborant(@Valid @RequestBody CreateStaffRequest req) {
        return adminUserService.createLaborant(req);
    }

    @PostMapping("/cashiers")
    @ResponseStatus(HttpStatus.CREATED)
    public AdminUserResponse createCashier(@Valid @RequestBody CreateStaffRequest req) {
        return adminUserService.createCashier(req);
    }

    @PostMapping("/warehouse")
    @ResponseStatus(HttpStatus.CREATED)
    public AdminUserResponse createWarehouse(@Valid @RequestBody CreateStaffRequest req) {
        return adminUserService.createWarehouse(req);
    }

    @PatchMapping("/{id}/block")
    public AdminUserResponse block(@PathVariable Long id) {
        return adminUserService.block(id);
    }

    @PatchMapping("/{id}/unblock")
    public AdminUserResponse unblock(@PathVariable Long id) {
        return adminUserService.unblock(id);
    }

    @GetMapping("/{id}/permissions")
    public PermissionsResponse permissions(@PathVariable Long id) {
        return adminUserService.permissions(id);
    }

    /** {"permissions": ["CASH", "CRM"]} yoki {"permissions": null}: standartga qaytarish. */
    @PutMapping("/{id}/permissions")
    public PermissionsResponse setPermissions(@PathVariable Long id, @RequestBody PermissionsRequest req) {
        return adminUserService.setPermissions(id, req.permissions());
    }

    public record PermissionsRequest(List<Permission> permissions) {
    }

    /** Parolni unutgan foydalanuvchiga vaqtinchalik parol (faqat shu javobda ko'rinadi). */
    @PostMapping("/{id}/temp-password")
    public AdminUserService.TempPassword tempPassword(@AuthenticationPrincipal CurrentUser current, @PathVariable Long id) {
        return adminUserService.issueTemporaryPassword(current.id(), id);
    }

    @PostMapping("/{id}/2fa/reset")
    public AdminUserResponse resetTwoFactor(@AuthenticationPrincipal CurrentUser current, @PathVariable Long id) {
        return adminUserService.resetTwoFactor(current.id(), id);
    }

    @PostMapping("/{id}/logout-all")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void logoutEverywhere(@PathVariable Long id) {
        adminUserService.logoutEverywhere(id);
    }
}
