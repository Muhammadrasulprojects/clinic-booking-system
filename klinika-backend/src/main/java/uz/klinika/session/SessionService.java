package uz.klinika.session;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import uz.klinika.audit.AuditAction;
import uz.klinika.audit.AuditService;
import uz.klinika.common.NotFoundException;
import uz.klinika.user.User;
import uz.klinika.user.UserRepository;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Kirish seanslari (refresh token).
 *
 * Brauzer qisqa muddatli access token (15 daqiqa) bilan ishlaydi. Muddati tugaganda HttpOnly cookie'dagi
 * refresh token orqali yangisini oladi. Refresh token har ishlatilganda almashtiriladi (rotation):
 * eski token ikkinchi marta kelsa, u o'g'irlangan bo'lishi mumkin, shuning uchun butun seans yopiladi.
 * JavaScript cookie'ni o'qiy olmaydi, shuning uchun XSS orqali uzoq muddatli kirishni o'g'irlab bo'lmaydi.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SessionService {

    public static final Duration REMEMBER = Duration.ofDays(30);
    public static final Duration SHORT = Duration.ofHours(12);
    /** Bir nechta tab bir vaqtda yangilasa, eski token shu vaqt ichida "o'g'irlik" hisoblanmaydi. */
    static final Duration REUSE_GRACE = Duration.ofSeconds(30);

    private final UserSessionRepository sessionRepository;
    private final UserRepository userRepository;
    private final AuditService auditService;
    private final Clock clock;

    public record Issued(String token, UserSession session, User user) {
    }

    @Transactional
    public Issued start(User user, ClientInfo client, boolean remember) {
        LocalDateTime now = LocalDateTime.now(clock);
        String raw = Tokens.random(32);
        UserSession s = new UserSession();
        s.setUserId(user.getId());
        s.setTokenHash(Tokens.sha256(raw));
        s.setUserAgent(client.userAgent());
        s.setIp(client.ip());
        s.setRemember(remember);
        s.setCreatedAt(now);
        s.setLastUsedAt(now);
        s.setExpiresAt(now.plus(remember ? REMEMBER : SHORT));
        return new Issued(raw, sessionRepository.save(s), user);
    }

    /** Refresh tokenni almashtiradi va foydalanuvchini qaytaradi. Xato bo'lsa 401. */
    @Transactional(noRollbackFor = BadCredentialsException.class)
    public Issued refresh(String raw, ClientInfo client) {
        if (raw == null || raw.isBlank()) throw expired();
        LocalDateTime now = LocalDateTime.now(clock);
        String hash = Tokens.sha256(raw);
        UserSession s = sessionRepository.findByTokenHash(hash).orElse(null);
        if (s == null) {
            sessionRepository.findByPreviousHash(hash).ifPresent(old -> onReuse(old, now));
            throw expired();
        }
        if (!s.isActive(now)) throw expired();
        User user = userRepository.findById(s.getUserId()).orElseThrow(SessionService::expired);
        if (!user.isEnabled()) {
            s.setRevokedAt(now);
            throw new BadCredentialsException("Akkaunt bloklangan. Klinika ma'muriyatiga murojaat qiling");
        }
        String next = Tokens.random(32);
        s.setPreviousHash(hash);
        s.setTokenHash(Tokens.sha256(next));
        s.setRotatedAt(now);
        s.setLastUsedAt(now);
        if (client.ip() != null) s.setIp(client.ip());
        if (client.userAgent() != null) s.setUserAgent(client.userAgent());
        if (s.isRemember()) s.setExpiresAt(now.plus(REMEMBER)); // faol foydalanuvchi har 30 kunda qayta kirmaydi
        return new Issued(next, s, user);
    }

    private void onReuse(UserSession old, LocalDateTime now) {
        if (old.getRotatedAt() != null && old.getRotatedAt().plus(REUSE_GRACE).isAfter(now)) {
            // Ikkinchi tab bir vaqtda yangiladi: u bir zumdan keyin yangi cookie bilan qayta urinadi
            throw new SessionRetryException();
        }
        if (old.getRevokedAt() == null) {
            old.setRevokedAt(now);
            userRepository.findById(old.getUserId()).ifPresent(u ->
                    auditService.record(u, AuditAction.TOKEN_REUSE_DETECTED,
                            "Seans #" + old.getId() + " yopildi (" + old.getIp() + ")"));
            log.warn("Eski refresh token qayta ishlatildi: seans {} yopildi", old.getId());
        }
    }

    @Transactional
    public void logout(String raw) {
        if (raw == null || raw.isBlank()) return;
        sessionRepository.findByTokenHash(Tokens.sha256(raw)).ifPresent(s -> {
            if (s.getRevokedAt() == null) s.setRevokedAt(LocalDateTime.now(clock));
        });
    }

    @Transactional(readOnly = true)
    public List<SessionResponse> list(Long userId, String currentRaw) {
        String current = currentRaw == null ? null : Tokens.sha256(currentRaw);
        return sessionRepository.findActive(userId, LocalDateTime.now(clock)).stream()
                .map(s -> SessionResponse.from(s, s.getTokenHash().equals(current)))
                .toList();
    }

    /** Bitta qurilmani chiqarish. U qurilmadagi access token ko'pi bilan 15 daqiqa ishlaydi, keyin yangilanmaydi. */
    @Transactional
    public void revoke(Long userId, Long sessionId) {
        UserSession s = sessionRepository.findById(sessionId)
                .filter(x -> x.getUserId().equals(userId))
                .orElseThrow(() -> new NotFoundException("Seans topilmadi"));
        if (s.getRevokedAt() == null) s.setRevokedAt(LocalDateTime.now(clock));
    }

    /** Barcha qurilmalardan chiqish: refresh tokenlar yopiladi, berilgan access tokenlar ham darhol bekor bo'ladi. */
    @Transactional
    public void revokeAll(Long userId) {
        LocalDateTime now = LocalDateTime.now(clock);
        sessionRepository.revokeAll(userId, now);
        userRepository.findById(userId).ifPresent(u -> u.setTokensValidAfter(now));
    }

    @Scheduled(cron = "0 30 3 * * *")
    @Transactional
    public void cleanup() {
        int removed = sessionRepository.deleteOld(LocalDateTime.now(clock).minusDays(30));
        if (removed > 0) log.info("Eski seanslar o'chirildi: {}", removed);
    }

    private static BadCredentialsException expired() {
        return new BadCredentialsException("Seans tugagan. Qaytadan kiring");
    }
}
