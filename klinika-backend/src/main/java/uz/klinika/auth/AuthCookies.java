package uz.klinika.auth;

import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;
import uz.klinika.session.SessionService;

import java.time.Duration;

/**
 * Refresh token cookie'si. Faqat HttpOnly cookie'da yuradi: JavaScript uni o'qiy olmaydi (XSS'dan himoya),
 * SameSite=Strict boshqa saytdan yuborilgan so'rovlarga qo'shilmaydi (CSRF'dan himoya),
 * Path=/api/auth: oddiy API so'rovlariga umuman qo'shilmaydi.
 * Secure (faqat HTTPS): productionda doim yoqiladi, lokal http://localhost uchun o'chiq.
 */
@Component
public class AuthCookies {

    public static final String NAME = "klinika_rt";
    private static final String PATH = "/api/auth";

    private final boolean secure;

    public AuthCookies(@Value("${app.env:dev}") String env,
                       @Value("${app.auth.cookie-secure:false}") boolean cookieSecure) {
        this.secure = cookieSecure || "production".equalsIgnoreCase(env);
    }

    /** JSON javob qaytaradi; yangi seans bo'lsa, cookie qo'yadi. */
    public AuthResponse apply(AuthService.Result result, HttpServletResponse response) {
        if (result.session() != null) set(response, result.session());
        return result.body();
    }

    public void set(HttpServletResponse response, SessionService.Issued session) {
        ResponseCookie.ResponseCookieBuilder cookie = ResponseCookie.from(NAME, session.token())
                .httpOnly(true).secure(secure).sameSite("Strict").path(PATH);
        // "Meni eslab qol" belgilanmagan bo'lsa: brauzer yopilganda cookie o'chadi (seans cookie)
        if (session.session().isRemember()) cookie.maxAge(SessionService.REMEMBER);
        response.addHeader(HttpHeaders.SET_COOKIE, cookie.build().toString());
    }

    public void clear(HttpServletResponse response) {
        response.addHeader(HttpHeaders.SET_COOKIE, ResponseCookie.from(NAME, "")
                .httpOnly(true).secure(secure).sameSite("Strict").path(PATH)
                .maxAge(Duration.ZERO).build().toString());
    }
}
