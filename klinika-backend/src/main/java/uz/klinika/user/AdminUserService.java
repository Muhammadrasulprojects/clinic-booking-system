package uz.klinika.user;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import uz.klinika.appointment.AppointmentRepository;
import uz.klinika.audit.AuditAction;
import uz.klinika.audit.AuditService;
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
    private final AuditService auditService;
    private final Clock clock;

    /** role: PATIENT (standart), RECEPTIONIST yoki LABORANT. */
    @Transactional(readOnly = true)
    public PageResponse<AdminUserResponse> search(Role role, String q, int page, int size) {
        Role target = role == null ? Role.PATIENT : role;
        if (target != Role.PATIENT && target != Role.RECEPTIONIST && target != Role.LABORANT) {
            throw new BadRequestException("Bu yerda faqat bemor, registrator va laborantlar ko'rsatiladi");
        }
        String pattern = q == null || q.isBlank() ? "" : "%" + q.trim().toLowerCase(Locale.ROOT) + "%";
        var pageable = PageRequests.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt"));
        return PageResponse.from(userRepository.search(target, pattern, pageable).map(AdminUserResponse::from));
    }

    @Transactional
    public AdminUserResponse createReceptionist(CreateStaffRequest req) {
        return createStaff(req, Role.RECEPTIONIST, AuditAction.RECEPTIONIST_CREATED);
    }

    @Transactional
    public AdminUserResponse createLaborant(CreateStaffRequest req) {
        return createStaff(req, Role.LABORANT, AuditAction.LABORANT_CREATED);
    }

    private AdminUserResponse createStaff(CreateStaffRequest req, Role role, AuditAction action) {
        String email = AuthService.normalize(req.email());
        if (userRepository.existsByEmail(email)) {
            throw new ConflictException("Bu email bilan foydalanuvchi allaqachon mavjud");
        }
        User user = userRepository.save(new User(email, passwordEncoder.encode(req.password()),
                req.fullName().trim(), req.phone(), role));
        auditService.log(action, "user", user.getId(), email);
        return AdminUserResponse.from(user);
    }

    /**
     * Bloklangan foydalanuvchi tizimga kira olmaydi, joriy tokeni ham darhol ishlamay qoladi.
     * Bemor bloklansa, uning kelgusi qabullari bekor qilinadi.
     */
    @Transactional
    public AdminUserResponse block(Long userId) {
        User user = loadManageable(userId);
        user.setEnabled(false);
        userRepository.flush();
        auditService.log(AuditAction.USER_BLOCKED, "user", user.getId(), user.getEmail());
        AdminUserResponse response = AdminUserResponse.from(user);
        if (user.getRole() == Role.PATIENT) {
            // Bu so'rov persistence context'ni tozalaydi, shuning uchun javob oldindan tayyorlandi
            appointmentRepository.cancelFutureForPatient(user.getId(), LocalDateTime.now(clock));
        }
        return response;
    }

    @Transactional
    public AdminUserResponse unblock(Long userId) {
        User user = loadManageable(userId);
        user.setEnabled(true);
        auditService.log(AuditAction.USER_UNBLOCKED, "user", user.getId(), user.getEmail());
        return AdminUserResponse.from(user);
    }

    private User loadManageable(Long id) {
        User user = userRepository.findById(id).orElseThrow(() -> new NotFoundException("Foydalanuvchi topilmadi"));
        if (user.getRole() != Role.PATIENT && user.getRole() != Role.RECEPTIONIST
                && user.getRole() != Role.LABORANT) {
            throw new BadRequestException("Bu yerda faqat bemor, registrator va laborant akkauntlarini bloklash mumkin");
        }
        return user;
    }
}
