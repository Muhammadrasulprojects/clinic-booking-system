package uz.klinika.session;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpHeaders;

/** So'rov qayerdan keldi: IP va brauzer (seanslar ro'yxatida "Chrome, Windows" ko'rinishida chiqadi). */
public record ClientInfo(String ip, String userAgent) {

    public static ClientInfo of(HttpServletRequest request) {
        String ua = request.getHeader(HttpHeaders.USER_AGENT);
        return new ClientInfo(cut(request.getRemoteAddr(), 64), ua == null ? null : cut(ua, 300));
    }

    public static ClientInfo unknown() {
        return new ClientInfo(null, null);
    }

    private static String cut(String s, int max) {
        return s == null || s.length() <= max ? s : s.substring(0, max);
    }

    /** "Chrome · Windows" kabi qisqa nom. Aniq bo'lmasa "Noma'lum qurilma". */
    public static String describe(String userAgent) {
        if (userAgent == null || userAgent.isBlank()) return null;
        String ua = userAgent;
        String browser = ua.contains("Edg/") ? "Edge"
                : ua.contains("OPR/") || ua.contains("Opera") ? "Opera"
                : ua.contains("YaBrowser") ? "Yandex"
                : ua.contains("Firefox/") ? "Firefox"
                : ua.contains("Chrome/") ? "Chrome"
                : ua.contains("Safari/") ? "Safari"
                : ua.contains("okhttp") || ua.contains("Dart") ? "App"
                : null;
        String os = ua.contains("Windows") ? "Windows"
                : ua.contains("Android") ? "Android"
                : ua.contains("iPhone") ? "iPhone"
                : ua.contains("iPad") ? "iPad"
                : ua.contains("Mac OS") ? "macOS"
                : ua.contains("Linux") ? "Linux"
                : null;
        if (browser == null && os == null) return null;
        if (browser == null) return os;
        if (os == null) return browser;
        return browser + " · " + os;
    }
}
