package uz.klinika.auth;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import uz.klinika.user.Role;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import uz.klinika.session.ClientInfo;

/** Ochiq kirish manzillari. Refresh token cookie'si haqida: AuthCookies. */
@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;
    private final AuthCookies cookies;

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public AuthResponse register(@Valid @RequestBody RegisterRequest req, HttpServletRequest http,
                                 HttpServletResponse response) {
        return cookies.apply(authService.register(req, ClientInfo.of(http)), response);
    }

    @PostMapping("/login")
    public AuthResponse login(@Valid @RequestBody LoginRequest req, HttpServletRequest http,
                              HttpServletResponse response) {
        return cookies.apply(authService.login(req, ClientInfo.of(http)), response);
    }

    /** Ro'yxatdan o'tgandan keyin emailga kelgan 6 xonali kod: to'g'ri bo'lsa, darhol tizimga kiradi. */
    @PostMapping("/verify-email")
    public AuthResponse verifyEmail(@Valid @RequestBody AuthDtos.VerifyEmailRequest req, HttpServletRequest http,
                                    HttpServletResponse response) {
        return cookies.apply(authService.verifyEmail(req.email(), req.code(), ClientInfo.of(http)), response);
    }

    /** activated=true: email ishlamagani uchun kod o'rniga akkaunt darhol faollashtirildi (16.10), endi kirish mumkin. */
    @PostMapping("/verify-email/resend")
    public java.util.Map<String, Boolean> resendVerification(@Valid @RequestBody AuthDtos.ForgotPasswordRequest req) {
        return java.util.Map.of("activated", authService.resendVerification(req.email()));
    }

    /** "Parolni unutdingizmi?" sahifasi: email va Telegram orqali tiklash yoqilganmi. */
    @GetMapping("/recovery")
    public AuthService.RecoveryOptions recovery() {
        return authService.recoveryOptions();
    }

    /** Kirish sahifasidagi "Demo sifatida kirish" tugmalari: qaysi rollar bor. */
    @GetMapping("/demo")
    public DemoInfo demo() {
        var roles = authService.demoRoles();
        return new DemoInfo(!roles.isEmpty(), roles);
    }

    public record DemoInfo(boolean enabled, java.util.List<Role> roles) {
    }

    @PostMapping("/demo")
    public AuthResponse demoLogin(@RequestBody DemoRequest req, HttpServletRequest http, HttpServletResponse response) {
        return cookies.apply(authService.demoLogin(req.role(), ClientInfo.of(http)), response);
    }

    public record DemoRequest(Role role) {
    }

    @PostMapping("/2fa")
    public AuthResponse twoFactor(@Valid @RequestBody AuthDtos.TwoFactorLoginRequest req, HttpServletRequest http,
                                  HttpServletResponse response) {
        return cookies.apply(authService.loginTwoFactor(req, ClientInfo.of(http)), response);
    }

    /** Sahifa ochilganda va access token muddati tugaganda chaqiriladi. Seans yo'q bo'lsa 401. */
    @PostMapping("/refresh")
    public AuthResponse refresh(@CookieValue(name = AuthCookies.NAME, required = false) String token,
                                HttpServletRequest http, HttpServletResponse response) {
        try {
            return cookies.apply(authService.refresh(token, ClientInfo.of(http)), response);
        } catch (BadCredentialsException e) {
            if (token != null) cookies.clear(response); // yaroqsiz cookie brauzerda qolmasin
            throw e;
        }
    }

    @PostMapping("/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void logout(@CookieValue(name = AuthCookies.NAME, required = false) String token,
                       HttpServletResponse response) {
        authService.logout(token);
        cookies.clear(response);
    }

    @PostMapping("/forgot-password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void forgot(@Valid @RequestBody AuthDtos.ForgotPasswordRequest req) {
        authService.forgotPassword(req.email());
    }

    @GetMapping("/reset-password/{token}")
    public java.util.Map<String, Boolean> resetTokenValid(@org.springframework.web.bind.annotation.PathVariable String token) {
        return java.util.Map.of("valid", authService.resetTokenValid(token));
    }

    @PostMapping("/reset-password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void reset(@Valid @RequestBody AuthDtos.ResetPasswordRequest req, HttpServletResponse response) {
        authService.resetPassword(req);
        cookies.clear(response);
    }
}
