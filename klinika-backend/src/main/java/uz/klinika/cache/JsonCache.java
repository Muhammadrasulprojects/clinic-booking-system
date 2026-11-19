package uz.klinika.cache;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;
import uz.klinika.config.AppProperties;

import java.time.Duration;
import java.util.function.Supplier;

/**
 * Redis ustidagi oddiy kesh: qiymat JSON matn sifatida saqlanadi.
 * Kesh yordamchi narsa: Redis ishlamay qolsa, xato bermaymiz, ma'lumotni bazadan olamiz.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class JsonCache {

    private final StringRedisTemplate redis;
    private final ObjectMapper objectMapper;
    private final AppProperties props;

    public <T> T get(String key, TypeReference<T> type, Duration ttl, Supplier<T> loader) {
        if (!props.redis().enabled()) {
            return loader.get();
        }
        try {
            String cached = redis.opsForValue().get(key);
            if (cached != null) {
                return objectMapper.readValue(cached, type);
            }
        } catch (Exception e) {
            log.warn("Keshdan o'qib bo'lmadi ({}): {}", key, e.getMessage());
            return loader.get();
        }
        T value = loader.get();
        try {
            redis.opsForValue().set(key, objectMapper.writeValueAsString(value), ttl);
        } catch (Exception e) {
            log.warn("Keshga yozib bo'lmadi ({}): {}", key, e.getMessage());
        }
        return value;
    }

    /** Hisoblagichni bittaga oshiradi. Redis ishlamasa -1 qaytaradi. */
    public long increment(String key) {
        if (!props.redis().enabled()) return -1;
        try {
            Long value = redis.opsForValue().increment(key);
            return value == null ? -1 : value;
        } catch (Exception e) {
            log.warn("Redis hisoblagichi ishlamadi ({}): {}", key, e.getMessage());
            return -1;
        }
    }

    public String read(String key) {
        if (!props.redis().enabled()) return null;
        try {
            return redis.opsForValue().get(key);
        } catch (Exception e) {
            return null;
        }
    }
}
