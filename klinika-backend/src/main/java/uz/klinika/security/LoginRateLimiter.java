package uz.klinika.security;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import uz.klinika.common.TooManyRequestsException;

import java.time.Duration;

/**
 * Parolni tanlab topishga (brute force) qarshi himoya:
 * bitta email + IP juftligi uchun 15 daqiqada 5 tadan ortiq xato urinishga ruxsat berilmaydi.
 * Hisob qayerda saqlanishi LoginAttempts'ga bog'liq: odatda Redis, u o'chirilgan bo'lsa xotira.
 */
@Component
@RequiredArgsConstructor
public class LoginRateLimiter {

    static final int MAX_FAILURES = 5;
    static final Duration WINDOW = Duration.ofMinutes(15);

    private final LoginAttempts attempts;

    public void checkAllowed(String key) {
        if (attempts.failures(key) >= MAX_FAILURES) {
            throw new TooManyRequestsException(
                    "Juda ko'p noto'g'ri urinish. " + WINDOW.toMinutes() + " daqiqadan keyin qayta urinib ko'ring");
        }
    }

    public void recordFailure(String key) {
        attempts.recordFailure(key);
    }

    public void reset(String key) {
        attempts.reset(key);
    }
}
