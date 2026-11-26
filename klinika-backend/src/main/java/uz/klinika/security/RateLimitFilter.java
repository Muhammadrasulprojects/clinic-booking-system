package uz.klinika.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.web.filter.OncePerRequestFilter;
import uz.klinika.common.I18n;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Bitta IP manzildan keladigan so'rovlarni daqiqasiga cheklaydi (botlar, parol tanlash, sahifani "urib" qo'yish).
 * Ikki chegara: barcha /api so'rovlari va alohida qat'iyroq "auth" chegarasi (kirish, ro'yxatdan o'tish,
 * ma'lumotnoma tekshirish). Hisob Redis'da (bir nechta backend nusxasi bo'lsa ham umumiy), Redis ishlamasa xotirada.
 *
 * Shu yerda API javoblariga qat'iy xavfsizlik sarlavhalari ham qo'yiladi: JSON hech qachon sahifa sifatida
 * ishga tushmasin va boshqa saytga iframe ichida qo'yilmasin.
 */
@Slf4j
public class RateLimitFilter extends OncePerRequestFilter {

    private final StringRedisTemplate redis;
    private final boolean enabled;
    private final boolean redisEnabled;
    private final int perMinute;
    private final int authPerMinute;
    private final Map<String, AtomicInteger> local = new ConcurrentHashMap<>();
    private volatile long localMinute = -1;

    /** SecurityConfig yaratadi (Spring bean emas: aks holda filtr ikki marta ro'yxatga olinadi). */
    public RateLimitFilter(StringRedisTemplate redis, boolean enabled, boolean redisEnabled, int perMinute,
                           int authPerMinute) {
        this.redis = redis;
        this.enabled = enabled;
        this.redisEnabled = redisEnabled;
        this.perMinute = perMinute;
        this.authPerMinute = authPerMinute;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !request.getRequestURI().startsWith("/api/");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        response.setHeader("Content-Security-Policy", "default-src 'none'; frame-ancestors 'none'");
        response.setHeader("Referrer-Policy", "no-referrer");
        response.setHeader("Permissions-Policy", "camera=(), microphone=(), geolocation=()");

        if (enabled && !"OPTIONS".equals(request.getMethod())) {
            String ip = request.getRemoteAddr();
            long minute = System.currentTimeMillis() / 60_000;
            if (isAuthPath(request) && over("auth", ip, minute, authPerMinute)
                    || over("all", ip, minute, perMinute)) {
                reject(request, response, minute);
                return;
            }
        }
        chain.doFilter(request, response);
    }

    static boolean isAuthPath(HttpServletRequest request) {
        String uri = request.getRequestURI();
        // Seansni yangilash va chiqish parol tanlashga ishlatilmaydi (256 bitli tasodifiy token), ular umumiy chegarada
        return uri.startsWith("/api/auth/") && "POST".equals(request.getMethod())
                && !uri.equals("/api/auth/refresh") && !uri.equals("/api/auth/logout")
                && !uri.startsWith("/api/auth/sessions")
                || uri.startsWith("/api/verify/");
    }

    private boolean over(String bucket, String ip, long minute, int limit) {
        String key = "rl:" + bucket + ":" + ip + ":" + minute;
        if (redisEnabled) {
            try {
                Long count = redis.opsForValue().increment(key);
                if (count != null && count == 1) redis.expire(key, Duration.ofSeconds(70));
                return count != null && count > limit;
            } catch (RuntimeException e) {
                log.debug("Redis ishlamayapti, so'rovlar xotirada sanaladi: {}", e.getMessage());
            }
        }
        if (localMinute != minute) {
            // Har daqiqada eski hisoblagichlar tozalanadi: xotira o'smaydi
            local.clear();
            localMinute = minute;
        }
        return local.computeIfAbsent(key, k -> new AtomicInteger()).incrementAndGet() > limit;
    }

    private static void reject(HttpServletRequest request, HttpServletResponse response, long minute) throws IOException {
        long retry = Math.max(1, (minute + 1) * 60 - System.currentTimeMillis() / 1000);
        response.setStatus(429);
        response.setHeader("Retry-After", String.valueOf(retry));
        response.setContentType("application/json");
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        String text = I18n.tr("Juda ko'p so'rov yuborildi. " + retry + " soniyadan keyin qayta urinib ko'ring.",
                I18n.fromHeader(request));
        response.getWriter().write("{\"status\":429,\"message\":\"" + text.replace("\"", "'") + "\"}");
    }
}
