package uz.klinika.security;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

/**
 * Hisob Redis'da: server qayta ishga tushsa ham saqlanadi va bir nechta server nusxasi uchun umumiy bo'ladi.
 * Kalit birinchi xato urinishdan 15 daqiqa o'tgach o'zi o'chadi (TTL), tozalash vazifasi kerak emas.
 * Redis ishlamay qolsa, login'ni to'xtatmaymiz ("fail open"): foydalanuvchilar tizimga kira olishi muhimroq.
 */
@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "app.redis.enabled", havingValue = "true", matchIfMissing = true)
public class RedisLoginAttempts implements LoginAttempts {

    private static final String PREFIX = "login:fail:";

    private final StringRedisTemplate redis;

    @Override
    public int failures(String key) {
        try {
            String value = redis.opsForValue().get(PREFIX + key);
            return value == null ? 0 : Integer.parseInt(value);
        } catch (RuntimeException e) {
            log.warn("Redis ishlamayapti, login cheklovi vaqtincha o'chiq: {}", e.getMessage());
            return 0;
        }
    }

    @Override
    public void recordFailure(String key) {
        try {
            Long count = redis.opsForValue().increment(PREFIX + key);
            if (count != null && count == 1L) {
                redis.expire(PREFIX + key, LoginRateLimiter.WINDOW);
            }
        } catch (RuntimeException e) {
            log.warn("Redis ishlamayapti, xato urinish hisobga olinmadi: {}", e.getMessage());
        }
    }

    @Override
    public void reset(String key) {
        try {
            redis.delete(PREFIX + key);
        } catch (RuntimeException e) {
            log.warn("Redis ishlamayapti: {}", e.getMessage());
        }
    }
}
