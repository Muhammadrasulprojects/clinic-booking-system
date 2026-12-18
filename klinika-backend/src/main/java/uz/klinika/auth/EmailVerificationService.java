package uz.klinika.auth;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import uz.klinika.audit.AuditAction;
import uz.klinika.audit.AuditService;
import uz.klinika.common.BadRequestException;
import uz.klinika.common.TooManyRequestsException;
import uz.klinika.notification.MailService;
import uz.klinika.session.Tokens;
import uz.klinika.user.User;

import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;

/**
 * Haqiqiy email (16.6): saytda ro'yxatdan o'tgan bemor emailiga 6 xonali kod boradi. Kodni kiritmaguncha
 * akkaunt ishlamaydi: o'ylab topilgan yoki boshqa birovning emaili bilan ro'yxatdan o'tib bo'lmaydi.
 *
 * Himoya: kod 15 daqiqa amal qiladi, 5 marta noto'g'ri kiritilsa yaroqsiz bo'ladi; qayta yuborish kamida
 * 60 soniyadan keyin va soatiga 5 martadan ko'p emas. Bazada kodning SHA-256 xeshi saqlanadi.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class EmailVerificationService {

    static final Duration TTL = Duration.ofMinutes(15);
    static final int MAX_ATTEMPTS = 5;
    static final int MAX_PER_HOUR = 5;
    static final Duration RESEND_GAP = Duration.ofSeconds(60);

    private static final SecureRandom RANDOM = new SecureRandom();

    private final EmailVerificationRepository repository;
    private final MailService mailService;
    private final AuditService auditService;
    private final Clock clock;

    /** Yangi kod yaratadi va yuboradi (eskilari yaroqsiz bo'ladi). Chastota cheklovini chaqiruvchi tekshiradi. */
    @Transactional
    public boolean start(User user) {
        LocalDateTime now = LocalDateTime.now(clock);
        repository.invalidateAll(user.getId(), now);
        String code = String.format("%06d", RANDOM.nextInt(1_000_000));
        EmailVerification v = new EmailVerification();
        v.setUserId(user.getId());
        v.setCodeHash(Tokens.sha256(user.getId() + ":" + code));
        v.setCreatedAt(now);
        v.setExpiresAt(now.plus(TTL));
        repository.save(v);
        return mailService.sendVerificationCode(user.getEmail(), user.getFullName(), user.getLang(), code);
    }

    /** "Kodni qayta yuborish": juda tez-tez bosilsa, rad etiladi. */
    @Transactional
    public boolean resend(User user) {
        LocalDateTime now = LocalDateTime.now(clock);
        var last = repository.findFirstByUserIdOrderByCreatedAtDesc(user.getId()).orElse(null);
        if (last != null && last.getCreatedAt().plus(RESEND_GAP).isAfter(now)) {
            throw new TooManyRequestsException("Yangi kodni bir daqiqadan keyin so'rang");
        }
        if (repository.countByUserIdAndCreatedAtAfter(user.getId(), now.minusHours(1)) >= MAX_PER_HOUR) {
            throw new TooManyRequestsException("Kod juda ko'p so'raldi. Bir soatdan keyin urinib ko'ring");
        }
        return start(user);
    }

    /**
     * Kodni tekshiradi. Noto'g'ri bo'lsa urinishlar soni oshadi: bu o'zgarish xato bilan birga saqlanishi
     * kerak, shuning uchun BadRequestException tranzaksiyani bekor qilmaydi.
     */
    @Transactional(noRollbackFor = BadRequestException.class)
    public void verify(User user, String code) {
        LocalDateTime now = LocalDateTime.now(clock);
        EmailVerification v = repository.findFirstByUserIdOrderByCreatedAtDesc(user.getId())
                .filter(x -> x.getUsedAt() == null && x.getExpiresAt().isAfter(now) && x.getAttempts() < MAX_ATTEMPTS)
                .orElseThrow(() -> new BadRequestException("Kod eskirgan. \"Kodni qayta yuborish\" tugmasini bosing"));
        String clean = code == null ? "" : code.replaceAll("\\s", "");
        if (!Tokens.equalsConstantTime(v.getCodeHash(), Tokens.sha256(user.getId() + ":" + clean))) {
            v.setAttempts(v.getAttempts() + 1);
            int left = MAX_ATTEMPTS - v.getAttempts();
            throw new BadRequestException(left > 0
                    ? "Kod noto'g'ri. Yana " + left + " marta urinish mumkin"
                    : "Kod noto'g'ri. \"Kodni qayta yuborish\" tugmasini bosing");
        }
        v.setUsedAt(now);
        user.setEmailVerified(true);
        auditService.record(user, AuditAction.EMAIL_VERIFIED, null);
    }
}
