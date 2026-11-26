package uz.klinika.auth;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import uz.klinika.audit.AuditAction;
import uz.klinika.audit.AuditService;
import uz.klinika.security.CurrentUser;
import uz.klinika.session.ClientInfo;
import uz.klinika.session.SessionResponse;
import uz.klinika.session.SessionService;

import java.util.List;

/**
 * Profildagi "Xavfsizlik" bo'limi: parol, faol seanslar, ikki bosqichli kirish.
 * Seans va parol manzillari /api/auth ostida, chunki refresh cookie faqat shu yo'lga yuboriladi
 * ("joriy qurilma"ni aniqlash va parol almashgach yangi cookie qo'yish uchun). Ular kirishni talab qiladi.
 */
@RestController
@RequiredArgsConstructor
public class AccountSecurityController {

    private final AuthService authService;
    private final SessionService sessionService;
    private final TwoFactorService twoFactorService;
    private final AuditService auditService;
    private final AuthCookies cookies;

    @PutMapping("/api/auth/password")
    public AuthResponse changePassword(@AuthenticationPrincipal CurrentUser current,
                                       @Valid @RequestBody AuthDtos.ChangePasswordRequest req,
                                       HttpServletRequest http, HttpServletResponse response) {
        return cookies.apply(authService.changePassword(current.id(), req, ClientInfo.of(http)), response);
    }

    @GetMapping("/api/auth/sessions")
    public List<SessionResponse> sessions(@AuthenticationPrincipal CurrentUser current,
                                          @CookieValue(name = AuthCookies.NAME, required = false) String token) {
        return sessionService.list(current.id(), token);
    }

    @DeleteMapping("/api/auth/sessions/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void revoke(@AuthenticationPrincipal CurrentUser current, @PathVariable Long id) {
        sessionService.revoke(current.id(), id);
        auditService.log(AuditAction.SESSION_REVOKED, "session", id, null);
    }

    /** Hamma qurilmalardan, shu jumladan shu brauzerdan chiqish. */
    @PostMapping("/api/auth/sessions/logout-all")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void logoutAll(@AuthenticationPrincipal CurrentUser current, HttpServletResponse response) {
        authService.logoutEverywhere(current.id());
        cookies.clear(response);
    }

    // ---------- Ikki bosqichli kirish ----------

    @GetMapping("/api/me/2fa")
    public TwoFactorService.Status twoFactorStatus(@AuthenticationPrincipal CurrentUser current) {
        return twoFactorService.status(current.id());
    }

    @PostMapping("/api/me/2fa/setup")
    public TwoFactorService.Setup setup(@AuthenticationPrincipal CurrentUser current) {
        return twoFactorService.setup(current.id());
    }

    /** Javob: zaxira kodlar. Ular faqat shu safar ko'rsatiladi. */
    @PostMapping("/api/me/2fa/enable")
    public RecoveryCodes enable(@AuthenticationPrincipal CurrentUser current,
                                @Valid @RequestBody AuthDtos.CodeRequest req) {
        return new RecoveryCodes(twoFactorService.enable(current.id(), req.code()));
    }

    @PostMapping("/api/me/2fa/disable")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void disable(@AuthenticationPrincipal CurrentUser current,
                        @Valid @RequestBody AuthDtos.DisableTwoFactorRequest req) {
        twoFactorService.disable(current.id(), req.password(), req.code());
    }

    @PostMapping("/api/me/2fa/recovery-codes")
    public RecoveryCodes regenerate(@AuthenticationPrincipal CurrentUser current,
                                    @Valid @RequestBody AuthDtos.CodeRequest req) {
        return new RecoveryCodes(twoFactorService.regenerateRecoveryCodes(current.id(), req.code()));
    }

    public record RecoveryCodes(List<String> codes) {
    }
}
