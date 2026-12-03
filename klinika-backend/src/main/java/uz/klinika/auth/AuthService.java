package uz.klinika.auth;

import uz.klinika.telegram.TelegramClient;
import io.jsonwebtoken.JwtException;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import uz.klinika.audit.AuditAction;
import uz.klinika.audit.AuditService;
import uz.klinika.common.BadRequestException;
import uz.klinika.common.DemoGuard;
import uz.klinika.config.DemoAccounts;
import uz.klinika.common.ConflictException;
import uz.klinika.common.I18n;
import uz.klinika.common.NotFoundException;
import uz.klinika.config.AppProperties;
import uz.klinika.notification.MailService;
import uz.klinika.promo.PromoService;
import uz.klinika.security.JwtService;
import uz.klinika.security.LoginRateLimiter;
import uz.klinika.security.PasswordPolicy;
import uz.klinika.session.ClientInfo;
import uz.klinika.session.SessionService;
import uz.klinika.session.Tokens;
import uz.klinika.user.Role;
import uz.klinika.user.User;
import uz.klinika.user.UserRepository;
import uz.klinika.user.UserResponse;

import java.time.Clock;
import java.time.Duration;
import java.util.Map;
import java.util.List;
import java.time.LocalDateTime;
import java.util.Locale;

/**
 * Kirish, ro'yxatdan o'tish, ikki bosqichli kirish, seansni yangilash va parol bilan bog'liq hamma narsa.
 *
 * Natija Result ko'rinishida qaytadi: JSON javob + (bo'lsa) yangi seans. Controller seans tokenini
 * HttpOnly cookie qilib qo'yadi, JSON'ga esa faqat qisqa muddatli access token tushadi.
 */
@Service
@RequiredArgsConstructor
public class AuthService {

    static final Duration RESET_TTL = Duration.ofMinutes(30);
    static final int RESETS_PER_HOUR = 3;

    private final UserRepository userRepository;
    private final TelegramClient telegramClient;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final LoginRateLimiter rateLimiter;
    private final PromoService promoService;
    private final SessionService sessionService;
    private final TwoFactorService twoFactorService;
    private final PasswordResetTokenRepository resetRepository;
    private final AuditService auditService;
    private final MailService mailService;
    private final AppProperties props;
    private final Clock clock;

    /** body: JSON javob; session: cookie'ga qo'yiladigan yangi seans (2FA bosqichida null). */
    public record Result(AuthResponse body, SessionService.Issued session) {
    }

    /** Ochiq ro'yxatdan o'tish faqat bemorlar uchun. Shifokorlarni admin yaratadi. */
    @Transactional
    public Result register(RegisterRequest req, ClientInfo client) {
        String email = normalize(req.email());
        if (userRepository.existsByEmail(email)) {
            throw new ConflictException("Bu email bilan foydalanuvchi allaqachon mavjud");
        }
        PasswordPolicy.check(req.password(), email, req.fullName());
        User user = new User(
                email, passwordEncoder.encode(req.password()), req.fullName().trim(), req.phone(), Role.PATIENT);
        if (req.lang() != null) {
            user.setLang(req.lang());
        }
        user.setPasswordChangedAt(LocalDateTime.now(clock));
        userRepository.save(user);
        promoService.attachInviter(user.getId(), req.referralCode());
        return issue(user, client, true);
    }

    /** Eski chaqiruvlar uchun (testlar): seans cookie'siz. */
    @Transactional
    public AuthResponse register(RegisterRequest req) {
        return register(req, ClientInfo.unknown()).body();
    }

    @Transactional
    public Result login(LoginRequest req, ClientInfo client) {
        String email = normalize(req.email());
        String key = email + "|" + client.ip();
        rateLimiter.checkAllowed(key);

        User user = userRepository.findByEmail(email).orElse(null);
        if (user == null || !passwordEncoder.matches(req.password(), user.getPasswordHash())) {
            rateLimiter.recordFailure(key);
            if (user == null) auditService.recordAnonymous(email, AuditAction.LOGIN_FAILED, "Akkaunt topilmadi");
            else auditService.record(user, AuditAction.LOGIN_FAILED, "Parol noto'g'ri");
            // Email bormi yoki parol xatomi, oshkor qilmaymiz
            throw new BadCredentialsException("Email yoki parol noto'g'ri");
        }
        if (!user.isEnabled()) {
            auditService.record(user, AuditAction.LOGIN_FAILED, "Akkaunt bloklangan");
            throw new DisabledException("Akkaunt bloklangan. Klinika ma'muriyatiga murojaat qiling");
        }
        rateLimiter.reset(key);
        if (user.isTotpEnabled()) {
            return new Result(AuthResponse.twoFactor(jwtService.challenge(user, req.rememberMe())), null);
        }
        auditService.record(user, AuditAction.LOGIN_SUCCESS, null);
        return issue(user, client, req.rememberMe());
    }

    /** "Demo sifatida kirish": parolsiz, faqat demo ma'lumotlar yoqilgan bo'lsa va faqat demo akkauntlarga. */
    @Transactional
    public Result demoLogin(Role role, ClientInfo client) {
        String email = role == null ? null : DemoAccounts.BY_ROLE.get(role);
        if (!props.init().demoData() || email == null) {
            throw new NotFoundException("Demo kirish mavjud emas");
        }
        User user = userRepository.findByEmail(email)
                .filter(u -> u.isDemo() && u.isEnabled())
                .orElseThrow(() -> new NotFoundException("Demo kirish mavjud emas"));
        auditService.record(user, AuditAction.LOGIN_SUCCESS, "demo");
        return issue(user, client, false);
    }

    /** Kirish sahifasi uchun: qaysi demo rollar bor (demo o'chiq bo'lsa, bo'sh ro'yxat). */
    @Transactional(readOnly = true)
    public List<Role> demoRoles() {
        if (!props.init().demoData()) return List.of();
        return DemoAccounts.BY_ROLE.entrySet().stream()
                .filter(e -> userRepository.findByEmail(e.getValue()).filter(u -> u.isDemo() && u.isEnabled()).isPresent())
                .map(Map.Entry::getKey).toList();
    }

    /** Eski chaqiruvlar uchun (testlar). */
    @Transactional
    public AuthResponse login(LoginRequest req, String clientIp) {
        return login(req, new ClientInfo(clientIp, null)).body();
    }

    /** 2-bosqich: parol to'g'ri edi, endi ilova kodi yoki zaxira kod. */
    @Transactional
    public Result loginTwoFactor(AuthDtos.TwoFactorLoginRequest req, ClientInfo client) {
        JwtService.Challenge challenge;
        try {
            challenge = jwtService.parseChallenge(req.challenge());
        } catch (JwtException | IllegalArgumentException e) {
            throw new BadCredentialsException("Sessiya muddati tugagan. Qaytadan kiring");
        }
        String key = "2fa|" + challenge.userId();
        rateLimiter.checkAllowed(key);
        User user = userRepository.findById(challenge.userId())
                .filter(User::isEnabled)
                .orElseThrow(() -> new BadCredentialsException("Sessiya muddati tugagan. Qaytadan kiring"));
        if (!twoFactorService.verify(user, req.code())) {
            rateLimiter.recordFailure(key);
            auditService.record(user, AuditAction.LOGIN_FAILED, "2FA kodi noto'g'ri");
            throw new BadCredentialsException("Kod noto'g'ri. Ilovadagi joriy kodni yoki zaxira kodni kiriting");
        }
        rateLimiter.reset(key);
        auditService.record(user, AuditAction.LOGIN_SUCCESS, "2FA");
        return issue(user, client, challenge.remember());
    }

    /** Access token muddati tugadi: cookie'dagi refresh token bilan yangisi beriladi (refresh token ham almashadi). */
    @Transactional(noRollbackFor = BadCredentialsException.class)
    public Result refresh(String refreshToken, ClientInfo client) {
        SessionService.Issued issued = sessionService.refresh(refreshToken, client);
        User user = issued.user();
        return new Result(new AuthResponse(jwtService.generate(user), UserResponse.from(user)), issued);
    }

    @Transactional
    public void logout(String refreshToken) {
        sessionService.logout(refreshToken);
    }

    /** Barcha qurilmalardan chiqish (shu qurilma ham). */
    @Transactional
    public void logoutEverywhere(Long userId) {
        User user = load(userId);
        DemoGuard.deny(user); // demo akkauntda boshqa mehmonlarni ham chiqarib yuborardi
        sessionService.revokeAll(userId);
        auditService.log(AuditAction.LOGOUT_ALL, "user", userId, null);
        mailService.sendSecurityNotice(user.getEmail(), user.getFullName(), user.getLang(), I18n.pick(user.getLang(),
                "Hisobingizdan barcha qurilmalarda chiqildi.",
                "Выполнен выход из аккаунта на всех устройствах.",
                "You were signed out of your account on all devices."));
    }

    /**
     * Parolni almashtirish. Boshqa qurilmalar chiqariladi; shu qurilma uchun yangi seans beriladi,
     * shuning uchun foydalanuvchi qayta kirishi shart emas.
     */
    @Transactional
    public Result changePassword(Long userId, AuthDtos.ChangePasswordRequest req, ClientInfo client) {
        User user = load(userId);
        DemoGuard.deny(user);
        String key = "pwd|" + userId;
        rateLimiter.checkAllowed(key);
        if (!passwordEncoder.matches(req.currentPassword(), user.getPasswordHash())) {
            rateLimiter.recordFailure(key);
            throw new BadRequestException("Joriy parol noto'g'ri");
        }
        rateLimiter.reset(key);
        if (passwordEncoder.matches(req.newPassword(), user.getPasswordHash())) {
            throw new BadRequestException("Yangi parol eskisidan farq qilsin");
        }
        PasswordPolicy.check(req.newPassword(), user.getEmail(), user.getFullName());
        setPassword(user, req.newPassword());
        auditService.log(AuditAction.PASSWORD_CHANGED, "user", userId, null);
        mailService.sendSecurityNotice(user.getEmail(), user.getFullName(), user.getLang(), I18n.pick(user.getLang(),
                "Hisobingiz paroli o'zgartirildi. Boshqa qurilmalardan chiqildi.",
                "Пароль вашего аккаунта изменён. Выполнен выход на других устройствах.",
                "Your account password was changed. Other devices were signed out."));
        // Yangi seans tokens_valid_after'dan keyin yaratiladi, shuning uchun uning access tokeni yaroqli
        return issue(user, client, true);
    }

    /** "Parolni unutdim": email bor-yo'qligidan qat'i nazar bir xil javob (akkauntlarni aniqlab bo'lmasin). */
    @Transactional
    public void forgotPassword(String rawEmail) {
        String email = normalize(rawEmail);
        User user = userRepository.findByEmail(email).orElse(null);
        // Demo akkauntga parolsiz kiriladi: tiklash kerak emas
        if (user == null || !user.isEnabled() || user.isDemo() || email.endsWith(MailService.LOCAL_EMAIL_SUFFIX)) {
            return;
        }
        LocalDateTime now = LocalDateTime.now(clock);
        if (resetRepository.countByUserIdAndCreatedAtAfter(user.getId(), now.minusHours(1)) >= RESETS_PER_HOUR) {
            return; // pochta qutisini to'ldirib yubormaslik uchun
        }
        resetRepository.invalidateAll(user.getId(), now);
        String raw = Tokens.random(32);
        PasswordResetToken t = new PasswordResetToken();
        t.setUserId(user.getId());
        t.setTokenHash(Tokens.sha256(raw));
        t.setCreatedAt(now);
        t.setExpiresAt(now.plus(RESET_TTL));
        resetRepository.save(t);
        auditService.record(user, AuditAction.PASSWORD_RESET_REQUESTED, null);
        String link = props.mail().siteUrl() + "/reset-password/" + raw;
        mailService.sendPasswordReset(user.getEmail(), user.getFullName(), user.getLang(), link);
        // Email o'chiq bo'lishi mumkin: Telegram ulangan bo'lsa, havola u yerga ham boradi
        if (user.getTelegramChatId() != null && telegramClient.configured()) {
            String lang = user.getLang();
            telegramClient.sendMessage(user.getTelegramChatId(), I18n.pick(lang,
                    "Parolni tiklash havolasi (30 daqiqa amal qiladi):\n" + link + "\n\nSiz so'ramagan bo'lsangiz, bu xabarni e'tiborsiz qoldiring.",
                    "Ссылка для восстановления пароля (действует 30 минут):\n" + link + "\n\nЕсли вы не запрашивали, просто проигнорируйте.",
                    "Password reset link (valid for 30 minutes):\n" + link + "\n\nIf you didn't request it, ignore this message."));
        }
    }

    /**
     * "Parolni unutdingizmi?" sahifasi uchun: qaysi yo'llar ishlaydi. Ikkalasi ham o'chiq bo'lsa, sahifa
     * "klinikaga murojaat qiling" deydi (registrator yoki admin vaqtinchalik parol beradi).
     */
    public RecoveryOptions recoveryOptions() {
        return new RecoveryOptions(props.mail().enabled(), telegramClient.configured());
    }

    public record RecoveryOptions(boolean email, boolean telegram) {
    }

    /** Havoladagi kalit bilan yangi parol. Barcha seanslar yopiladi: foydalanuvchi yangi parol bilan kiradi. */
    @Transactional
    public void resetPassword(AuthDtos.ResetPasswordRequest req) {
        LocalDateTime now = LocalDateTime.now(clock);
        PasswordResetToken t = resetRepository.findByTokenHash(Tokens.sha256(req.token()))
                .filter(x -> x.getUsedAt() == null && x.getExpiresAt().isAfter(now))
                .orElseThrow(() -> new BadRequestException("Havola eskirgan yoki allaqachon ishlatilgan. Yangisini so'rang"));
        User user = load(t.getUserId());
        PasswordPolicy.check(req.password(), user.getEmail(), user.getFullName());
        setPassword(user, req.password());
        resetRepository.invalidateAll(user.getId(), now);
        auditService.record(user, AuditAction.PASSWORD_RESET, null);
        mailService.sendSecurityNotice(user.getEmail(), user.getFullName(), user.getLang(), I18n.pick(user.getLang(),
                "Hisobingiz paroli tiklash havolasi orqali o'zgartirildi.",
                "Пароль вашего аккаунта изменён по ссылке восстановления.",
                "Your account password was changed using a reset link."));
    }

    /** Yangi parol: hamma seanslar yopiladi, eski access tokenlar ham ishlamay qoladi. */
    private void setPassword(User user, String password) {
        user.setPasswordHash(passwordEncoder.encode(password));
        user.setMustChangePassword(false); // admin bergan vaqtinchalik parol endi almashtirildi
        user.setPasswordChangedAt(LocalDateTime.now(clock));
        sessionService.revokeAll(user.getId());
    }

    private Result issue(User user, ClientInfo client, boolean remember) {
        SessionService.Issued session = sessionService.start(user, client, remember);
        return new Result(new AuthResponse(jwtService.generate(user), UserResponse.from(user)), session);
    }

    private User load(Long id) {
        return userRepository.findById(id).orElseThrow(() -> new NotFoundException("Foydalanuvchi topilmadi"));
    }

    public static String normalize(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }
}
