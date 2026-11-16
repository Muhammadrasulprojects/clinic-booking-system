package uz.klinika.user;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import uz.klinika.appointment.AppointmentRepository;
import uz.klinika.auth.AuthService;
import uz.klinika.common.BadRequestException;
import uz.klinika.common.ConflictException;
import uz.klinika.common.NotFoundException;
import uz.klinika.common.PageRequests;
import uz.klinika.common.PageResponse;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Locale;

/**
 * Bemor va registrator akkauntlarini boshqarish. Shifokorlar "Shifokorlar" bo'limida faolsizlantiriladi,
 * adminlarni esa bloklab bo'lmaydi (tizimdan hamma admin chiqib qolmasligi uchun).
 */
@Service
@RequiredArgsConstructor
public class AdminUserService {

    private final UserRepository userRepository;
    private final AppointmentRepository appointmentRepository;
    private final PasswordEncoder passwordEncoder;
    private final Clock clock;

    /** role: PATIENT (standart) yoki RECEPTIONIST. */
    @Transactional(readOnly = true)
    public PageResponse<AdminUserResponse> search(Role role, String q, int page, int size) {
        Role target = role == null ? Role.PATIENT : role;
        if (target != Role.PATIENT && target != Role.RECEPTIONIST) {
            throw new BadRequestException("Bu yerda faqat bemor va registratorlar ko'rsatiladi");
        }
        String pattern = q == null || q.isBlank() ? "" : "%" + q.trim().toLowerCase(Locale.ROOT) + "%";
        var pageable = PageRequests.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt"));
        return PageResponse.from(userRepository.search(target, pattern, pageable).map(AdminUserResponse::from));
    }

    @Transactional
    public AdminUserResponse createReceptionist(CreateStaffRequest req) {
        String email = AuthService.normalize(req.email());
        if (userRepository.existsByEmail(email)) {
            throw new ConflictException("Bu email bilan foydalanuvchi allaqachon mavjud");
        }
        User user = new User(email, passwordEncoder.encode(req.password()), req.fullName().trim(), req.phone(),
                Role.RECEPTIONIST);
        return AdminUserResponse.from(userRepository.save(user));
    }

    /**
     * Bloklangan foydalanuvchi tizimga kira olmaydi, joriy tokeni ham darhol ishlamay qoladi.
     * Bemor bloklansa, uning kelgusi qabullari bekor qilinadi.
     */
    @Transactional
    public AdminUserResponse block(Long userId) {
        User user = loadManageable(userId);
        user.setEnabled(false);
        if (user.getRole() == Role.PATIENT) {
            appointmentRepository.cancelFutureForPatient(user.getId(), LocalDateTime.now(clock));
        }
        return AdminUserResponse.from(user);
    }

    @Transactional
    public AdminUserResponse unblock(Long userId) {
        User user = loadManageable(userId);
        user.setEnabled(true);
        return AdminUserResponse.from(user);
    }

    private User loadManageable(Long id) {
        User user = userRepository.findById(id).orElseThrow(() -> new NotFoundException("Foydalanuvchi topilmadi"));
        if (user.getRole() != Role.PATIENT && user.getRole() != Role.RECEPTIONIST) {
            throw new BadRequestException("Bu yerda faqat bemor va registrator akkauntlarini bloklash mumkin");
        }
        return user;
    }
}
