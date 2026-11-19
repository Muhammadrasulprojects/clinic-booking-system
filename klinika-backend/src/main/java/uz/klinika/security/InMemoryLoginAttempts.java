package uz.klinika.security;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Redis o'chirilganda (testlar, oddiy lokal ishga tushirish) ishlatiladi. Server qayta ishga tushsa, hisob yo'qoladi. */
@Component
@ConditionalOnProperty(name = "app.redis.enabled", havingValue = "false")
public class InMemoryLoginAttempts implements LoginAttempts {

    private final Map<String, Deque<Instant>> failures = new ConcurrentHashMap<>();

    @Override
    public int failures(String key) {
        Deque<Instant> attempts = failures.get(key);
        if (attempts == null) return 0;
        synchronized (attempts) {
            prune(attempts);
            return attempts.size();
        }
    }

    @Override
    public void recordFailure(String key) {
        Deque<Instant> attempts = failures.computeIfAbsent(key, k -> new ArrayDeque<>());
        synchronized (attempts) {
            prune(attempts);
            attempts.addLast(Instant.now());
        }
    }

    @Override
    public void reset(String key) {
        failures.remove(key);
    }

    private void prune(Deque<Instant> attempts) {
        Instant border = Instant.now().minus(LoginRateLimiter.WINDOW);
        while (!attempts.isEmpty() && attempts.peekFirst().isBefore(border)) {
            attempts.pollFirst();
        }
    }
}
