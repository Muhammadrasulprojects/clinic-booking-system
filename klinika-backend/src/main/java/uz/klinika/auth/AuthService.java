package uz.klinika.auth;

import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import uz.klinika.common.ConflictException;
import uz.klinika.security.JwtService;
import uz.klinika.security.LoginRateLimiter;
import uz.klinika.user.Role;
import uz.klinika.user.User;
import uz.klinika.user.UserRepository;
import uz.klinika.user.UserResponse;

import java.util.Locale;

@Service
@RequiredArgsConstructor
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final LoginRateLimiter rateLimiter;

    /** Ochiq ro'yxatdan o'tish faqat bemorlar uchun. Shifokorlarni admin yaratadi. */
    @Transactional
    public AuthResponse register(RegisterRequest req) {
        String email = normalize(req.email());
        if (userRepository.existsByEmail(email)) {
            throw new ConflictException("Bu email bilan foydalanuvchi allaqachon mavjud");
        }
        User user = new User(
                email, passwordEncoder.encode(req.password()), req.fullName().trim(), req.phone(), Role.PATIENT);
        if (req.lang() != null) {
            user.setLang(req.lang());
        }
        userRepository.save(user);
        return new AuthResponse(jwtService.generate(user), UserResponse.from(user));
    }

    @Transactional(readOnly = true)
    public AuthResponse login(LoginRequest req, String clientIp) {
        String email = normalize(req.email());
        String key = email + "|" + clientIp;
        rateLimiter.checkAllowed(key);

        User user = userRepository.findByEmail(email)
                .filter(u -> passwordEncoder.matches(req.password(), u.getPasswordHash()))
                .orElse(null);
        if (user == null) {
            rateLimiter.recordFailure(key);
            // Email bormi yoki parol xatomi, oshkor qilmaymiz
            throw new BadCredentialsException("Email yoki parol noto'g'ri");
        }
        if (!user.isEnabled()) {
            throw new DisabledException("Akkaunt bloklangan. Klinika ma'muriyatiga murojaat qiling");
        }
        rateLimiter.reset(key);
        return new AuthResponse(jwtService.generate(user), UserResponse.from(user));
    }

    public static String normalize(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }
}
