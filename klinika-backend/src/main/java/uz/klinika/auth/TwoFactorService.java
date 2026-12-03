package uz.klinika.auth;

import uz.klinika.common.DemoGuard;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import uz.klinika.audit.AuditAction;
import uz.klinika.audit.AuditService;
import uz.klinika.common.BadRequestException;
import uz.klinika.common.ConflictException;
import uz.klinika.common.NotFoundException;
import uz.klinika.common.QrCodes;
import uz.klinika.security.SecretBox;
import uz.klinika.security.Totp;
import uz.klinika.session.Tokens;
import uz.klinika.user.User;
import uz.klinika.user.UserRepository;

import java.security.SecureRandom;
import java.time.Clock;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/**
 * Ikki bosqichli kirish (2FA): paroldan keyin telefon ilovasidagi 6 xonali kod so'raladi.
 * Telefon yo'qolsa, 10 ta bir martalik zaxira kod bilan kirish mumkin; ular faqat yoqilganda bir marta ko'rsatiladi.
 */
@Service
@RequiredArgsConstructor
public class TwoFactorService {

    static final String ISSUER = "BaxaMed";
    static final int RECOVERY_CODES = 10;
    private static final char[] CODE_ALPHABET = "abcdefghjkmnpqrstuvwxyz23456789".toCharArray(); // 0/o, 1/l yo'q
    private static final SecureRandom RANDOM = new SecureRandom();

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final SecretBox secretBox;
    private final AuditService auditService;
    private final Clock clock;

    /** secret: ilovaga qo'lda kiritish uchun; qrSvg: skanerlash uchun rasm. */
    public record Setup(String secret, String uri, String qrSvg) {
    }

    public record Status(boolean enabled, int recoveryCodesLeft) {
    }

    @Transactional(readOnly = true)
    public Status status(Long userId) {
        User user = load(userId);
        return new Status(user.isTotpEnabled(), countCodes(user));
    }

    /** 1-qadam: yangi kalit yaratiladi (hali yoqilmagan). Ilova kodni ko'rsatgach, enable() bilan tasdiqlanadi. */
    @Transactional
    public Setup setup(Long userId) {
        User user = load(userId);
        DemoGuard.deny(user);
        if (user.isTotpEnabled()) {
            throw new ConflictException("Ikki bosqichli kirish allaqachon yoqilgan");
        }
        String secret = Totp.newSecret();
        user.setTotpSecret(secretBox.encrypt(secret));
        user.setTotpLastStep(null);
        String uri = Totp.uri(ISSUER, user.getEmail(), secret);
        return new Setup(group(secret), uri, QrCodes.svg(uri));
    }

    /** 2-qadam: ilovadagi kod to'g'ri bo'lsa, 2FA yoqiladi va zaxira kodlar qaytariladi (faqat shu safar). */
    @Transactional
    public List<String> enable(Long userId, String code) {
        User user = load(userId);
        if (user.isTotpEnabled()) {
            throw new ConflictException("Ikki bosqichli kirish allaqachon yoqilgan");
        }
        if (user.getTotpSecret() == null) {
            throw new BadRequestException("Avval QR-kodni skanerlang");
        }
        if (!checkTotp(user, code)) {
            throw new BadRequestException("Kod noto'g'ri. Ilovadagi joriy kodni kiriting");
        }
        user.setTotpEnabled(true);
        List<String> codes = newRecoveryCodes(user);
        auditService.log(AuditAction.TWO_FACTOR_ENABLED, "user", user.getId(), null);
        return codes;
    }

    /** O'chirish uchun parol va joriy kod (yoki zaxira kod) kerak: o'g'irlangan seans 2FA'ni o'chira olmasin. */
    @Transactional
    public void disable(Long userId, String password, String code) {
        User user = load(userId);
        if (!user.isTotpEnabled()) return;
        if (password == null || !passwordEncoder.matches(password, user.getPasswordHash())) {
            throw new BadRequestException("Parol noto'g'ri");
        }
        if (!verify(user, code)) {
            throw new BadRequestException("Kod noto'g'ri");
        }
        clear(user);
        auditService.log(AuditAction.TWO_FACTOR_DISABLED, "user", user.getId(), null);
    }

    @Transactional
    public List<String> regenerateRecoveryCodes(Long userId, String code) {
        User user = load(userId);
        if (!user.isTotpEnabled()) {
            throw new BadRequestException("Ikki bosqichli kirish yoqilmagan");
        }
        if (!checkTotp(user, code)) {
            throw new BadRequestException("Kod noto'g'ri. Ilovadagi joriy kodni kiriting");
        }
        return newRecoveryCodes(user);
    }

    /** Admin: xodim telefonini yo'qotdi. 2FA o'chiriladi, xodim keyin o'zi qaytadan yoqadi. */
    @Transactional
    public void resetByAdmin(Long userId) {
        User user = load(userId);
        if (!user.isTotpEnabled() && user.getTotpSecret() == null) return;
        clear(user);
        auditService.log(AuditAction.TWO_FACTOR_RESET, "user", user.getId(), user.getEmail());
    }

    /** Kirishda: ilova kodi yoki zaxira kod (ishlatilgan zaxira kod o'chiriladi). */
    @Transactional
    public boolean verify(User user, String code) {
        if (code == null || code.isBlank()) return false;
        String clean = code.trim().toLowerCase(Locale.ROOT);
        if (clean.replaceAll("\\s", "").matches("\\d{6}")) {
            return checkTotp(user, clean);
        }
        return useRecoveryCode(user, clean);
    }

    private boolean checkTotp(User user, String code) {
        if (user.getTotpSecret() == null) return false;
        String secret = secretBox.decrypt(user.getTotpSecret());
        long step = Totp.verify(secret, code, clock.instant().getEpochSecond(), user.getTotpLastStep());
        if (step < 0) return false;
        user.setTotpLastStep(step); // shu kod ikkinchi marta ishlamaydi
        return true;
    }

    private boolean useRecoveryCode(User user, String code) {
        if (user.getRecoveryCodes() == null || user.getRecoveryCodes().isBlank()) return false;
        String hash = Tokens.sha256(code.replace("-", "").replace(" ", ""));
        List<String> left = new ArrayList<>(Arrays.asList(user.getRecoveryCodes().split(",")));
        boolean found = left.removeIf(h -> Tokens.equalsConstantTime(h, hash));
        if (!found) return false;
        user.setRecoveryCodes(String.join(",", left));
        auditService.record(user, AuditAction.RECOVERY_CODE_USED, "Qolgan zaxira kodlar: " + left.size());
        return true;
    }

    private List<String> newRecoveryCodes(User user) {
        List<String> codes = new ArrayList<>();
        List<String> hashes = new ArrayList<>();
        for (int i = 0; i < RECOVERY_CODES; i++) {
            StringBuilder sb = new StringBuilder();
            for (int j = 0; j < 8; j++) sb.append(CODE_ALPHABET[RANDOM.nextInt(CODE_ALPHABET.length)]);
            String raw = sb.toString();
            codes.add(raw.substring(0, 4) + "-" + raw.substring(4));
            hashes.add(Tokens.sha256(raw));
        }
        user.setRecoveryCodes(String.join(",", hashes));
        return codes;
    }

    private static int countCodes(User user) {
        String codes = user.getRecoveryCodes();
        return codes == null || codes.isBlank() ? 0 : codes.split(",").length;
    }

    private static void clear(User user) {
        user.setTotpEnabled(false);
        user.setTotpSecret(null);
        user.setTotpLastStep(null);
        user.setRecoveryCodes(null);
    }

    /** "ABCD EFGH ..." ko'rinishida: qo'lda kiritish osonroq. */
    private static String group(String secret) {
        return secret.replaceAll("(.{4})(?!$)", "$1 ");
    }

    private User load(Long id) {
        return userRepository.findById(id).orElseThrow(() -> new NotFoundException("Foydalanuvchi topilmadi"));
    }
}
