package uz.klinika.security;

import org.springframework.stereotype.Component;
import uz.klinika.common.TooManyRequestsException;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Parolni tanlab topishga (brute force) qarshi himoya:
 * bitta email + IP juftligi uchun 15 daqiqada 5 tadan ortiq xato urinishga ruxsat berilmaydi.
 * Xotirada saqlanadi, shuning uchun bitta server nusxasi uchun mos.
 * Bir nechta server bo'lsa, buni Redis'ga ko'chirish kerak bo'ladi.
 */
@Component
public class LoginRateLimiter {

    private static final int MAX_FAILURES = 5;
    private static final Duration WINDOW = Duration.ofMinutes(15);

    private final Map<String, Deque<Instant>> failures = new ConcurrentHashMap<>();

    public void checkAllowed(String key) {
        Deque<Instant> attempts = failures.get(key);
        if (attempts == null) return;
        synchronized (attempts) {
            prune(attempts);
            if (attempts.size() >= MAX_FAILURES) {
                throw new TooManyRequestsException(
                        "Juda ko'p noto'g'ri urinish. " + WINDOW.toMinutes() + " daqiqadan keyin qayta urinib ko'ring");
            }
        }
    }

    public void recordFailure(String key) {
        Deque<Instant> attempts = failures.computeIfAbsent(key, k -> new ArrayDeque<>());
        synchronized (attempts) {
            prune(attempts);
            attempts.addLast(Instant.now());
        }
    }

    public void reset(String key) {
        failures.remove(key);
    }

    private void prune(Deque<Instant> attempts) {
        Instant border = Instant.now().minus(WINDOW);
        while (!attempts.isEmpty() && attempts.peekFirst().isBefore(border)) {
            attempts.pollFirst();
        }
    }
}
