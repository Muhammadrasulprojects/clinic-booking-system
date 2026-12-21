package uz.klinika.user;

import uz.klinika.common.Phones;
import uz.klinika.common.World;
import uz.klinika.common.DemoGuard;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import uz.klinika.appointment.AppointmentRepository;
import uz.klinika.audit.AuditAction;
import uz.klinika.audit.AuditService;
import uz.klinika.auth.AuthService;
import uz.klinika.auth.TwoFactorService;
import uz.klinika.common.BadRequestException;
import uz.klinika.common.ConflictException;
import uz.klinika.common.ForbiddenException;
import uz.klinika.common.NotFoundException;
import uz.klinika.common.PageRequests;
import uz.klinika.common.PageResponse;
import uz.klinika.security.PasswordPolicy;
import uz.klinika.session.SessionService;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Bemor va registrator akkauntlarini boshqarish. Shifokorlar "Shifokorlar" bo'limida faolsizlantiriladi,
 * adminlarni esa bloklab bo'lmaydi (tizimdan hamma admin chiqib qolmasligi uchun).
 */
@Service
@RequiredArgsConstructor
public class AdminUserService {

    private final UserRepository userRepository;
    private final World world;
    private final AppointmentRepository appointmentRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuditService auditService;
    private final Clock clock;
    private final TwoFactorService twoFactorService;
    private final SessionService sessionService;

    /** role: PATIENT (standart), RECEPTIONIST, LABORANT, DOCTOR yoki ADMIN (ruxsat va 2FA'ni ko'rish uchun). */
    @Transactional(readOnly = true)
    public PageResponse<AdminUserResponse> search(Role role, String q, int page, int size) {
        Role target = role == null ? Role.PATIENT : role;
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

    @Transactional
    public AdminUserResponse createCashier(CreateStaffRequest req) {
        return createStaff(req, Role.CASHIER, AuditAction.CASHIER_CREATED);
    }

    @Transactional
    public AdminUserResponse createWarehouse(CreateStaffRequest req) {
        return createStaff(req, Role.WAREHOUSE, AuditAction.WAREHOUSE_CREATED);
    }

    private AdminUserResponse createStaff(CreateStaffRequest req, Role role, AuditAction action) {
        String email = AuthService.normalize(req.email());
        if (userRepository.existsByEmail(email)) {
            throw new ConflictException("Bu email bilan foydalanuvchi allaqachon mavjud");
        }
        PasswordPolicy.check(req.password(), email, req.fullName());
        User user = userRepository.save(new User(email, passwordEncoder.encode(req.password()),
                req.fullName().trim(), Phones.normalize(req.phone(), "phone", false), role));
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
        sessionService.revokeAll(user.getId()); // refresh tokenlar ham yopiladi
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

    // ---------- Ruxsatlar ----------

    @Transactional(readOnly = true)
    public PermissionsResponse permissions(Long userId) {
        return PermissionsResponse.of(loadStaff(userId));
    }

    /**
     * permissions = null: rol bo'yicha standartga qaytarish. Rolga tegishli bo'lmagan ruxsatlar e'tiborsiz qoladi.
     * O'zgarish darhol kuchga kiradi: ruxsatlar har so'rovda bazadan o'qiladi (JwtAuthFilter).
     */
    @Transactional
    public PermissionsResponse setPermissions(Long userId, List<Permission> permissions) {
        User user = loadStaff(userId);
        String before = Permission.format(Permission.effective(user.getRole(), user.getPermissions()));
        if (permissions == null) {
            user.setPermissions(null);
        } else {
            Set<Permission> chosen = EnumSet.noneOf(Permission.class);
            permissions.stream().filter(p -> p != null && p.appliesTo(user.getRole())).forEach(chosen::add);
            user.setPermissions(chosen.equals(Permission.defaults(user.getRole())) ? null : Permission.format(chosen));
        }
        String after = Permission.format(Permission.effective(user.getRole(), user.getPermissions()));
        if (!before.equals(after)) {
            auditService.log(AuditAction.PERMISSIONS_CHANGED, "user", user.getId(),
                    user.getEmail() + ": " + (before.isEmpty() ? "-" : before) + " → " + (after.isEmpty() ? "-" : after));
            // Xodimning ochiq sahifasi menyu va tugmalarni darhol yangilaydi (qayta kirish shart emas)
            uz.klinika.live.LiveEvents.publish(uz.klinika.live.LiveMessage.account(user.getId()));
        }
        return PermissionsResponse.of(user);
    }

    /** Xodim telefonini yo'qotdi: 2FA o'chiriladi. O'zingizniki uchun profil sahifasidan foydalaning. */
    @Transactional
    public AdminUserResponse resetTwoFactor(Long adminId, Long userId) {
        if (adminId.equals(userId)) {
            throw new BadRequestException("O'z ikki bosqichli kirishingizni profil sahifasida o'chiring");
        }
        twoFactorService.resetByAdmin(userId);
        return AdminUserResponse.from(userRepository.findById(userId).orElseThrow());
    }

    /**
     * Foydalanuvchi parolini unutdi. Parollar bazada faqat xesh ko'rinishida saqlanadi (BCrypt), ularni hech kim,
     * admin ham ko'ra olmaydi. Shuning uchun admin yangi vaqtinchalik parol beradi: u faqat shu javobda bir marta
     * ko'rinadi, eski seanslar yopiladi va foydalanuvchi birinchi kirishda o'z parolini qo'yadi.
     */
    @Transactional
    public TempPassword issueTemporaryPassword(Long adminId, Long userId) {
        User user = userRepository.findById(userId).orElseThrow(() -> new NotFoundException("Foydalanuvchi topilmadi"));
        if (adminId.equals(userId)) {
            throw new BadRequestException("O'z parolingizni profil sahifasida almashtiring");
        }
        if (user.getRole() == Role.ADMIN) {
            throw new ForbiddenException("Boshqa adminning parolini almashtirib bo'lmaydi");
        }
        DemoGuard.deny(user);
        return setTemporaryPassword(user);
    }

    public record TempPassword(String email, String password) {
    }

    /**
     * Registrator bemorga vaqtinchalik parol beradi (bemor klinikaga kelgan yoki qo'ng'iroq qilgan, shaxsini
     * tekshirgan holda). Faqat bemor akkauntiga va faqat o'z dunyosidagi bemorga.
     */
    @Transactional
    public TempPassword issuePatientTemporaryPassword(Long patientId) {
        User user = userRepository.findById(patientId)
                .filter(u -> u.getRole() == Role.PATIENT)
                .orElseThrow(() -> new NotFoundException("Bemor topilmadi"));
        world.check(user);
        DemoGuard.deny(user);
        if (user.getEmail().endsWith(uz.klinika.notification.MailService.LOCAL_EMAIL_SUFFIX)) {
            throw new BadRequestException("Bu bemor saytda ro'yxatdan o'tmagan: unga parol kerak emas");
        }
        return setTemporaryPassword(user);
    }

    private TempPassword setTemporaryPassword(User user) {
        String password = TempPasswords.generate();
        user.setPasswordHash(passwordEncoder.encode(password));
        user.setPasswordChangedAt(LocalDateTime.now(clock));
        user.setMustChangePassword(true);
        sessionService.revokeAll(user.getId());
        auditService.log(AuditAction.TEMP_PASSWORD_ISSUED, "user", user.getId(), user.getEmail());
        return new TempPassword(user.getEmail(), password);
    }

    /** Akkaunt o'g'irlangan bo'lishi mumkin: uning barcha qurilmalari darhol chiqariladi. */
    @Transactional
    public void logoutEverywhere(Long userId) {
        User user = userRepository.findById(userId).orElseThrow(() -> new NotFoundException("Foydalanuvchi topilmadi"));
        sessionService.revokeAll(user.getId());
        auditService.log(AuditAction.LOGOUT_ALL, "user", user.getId(), user.getEmail());
    }

    private User loadStaff(Long id) {
        User user = userRepository.findById(id).orElseThrow(() -> new NotFoundException("Foydalanuvchi topilmadi"));
        if (user.getRole() == Role.PATIENT || user.getRole() == Role.ADMIN) {
            throw new BadRequestException("Ruxsatlar faqat xodimlar uchun belgilanadi. Admin hamma narsaga ruxsatga ega");
        }
        return user;
    }

    private User loadManageable(Long id) {
        User user = userRepository.findById(id).orElseThrow(() -> new NotFoundException("Foydalanuvchi topilmadi"));
        if (user.getRole() == Role.ADMIN || user.getRole() == Role.DOCTOR) {
            throw new BadRequestException("Bu yerda faqat bemor, registrator, laborant, kassir va omborchi akkauntlarini bloklash mumkin");
        }
        return user;
    }
}
