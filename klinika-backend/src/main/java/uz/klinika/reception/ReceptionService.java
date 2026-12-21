package uz.klinika.reception;

import uz.klinika.common.World;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import uz.klinika.auth.AuthService;
import uz.klinika.common.ConflictException;
import uz.klinika.common.PageRequests;
import uz.klinika.notification.MailService;
import uz.klinika.user.AdminUserResponse;
import uz.klinika.common.PersonNames;
import uz.klinika.user.PatientContacts;
import uz.klinika.user.Role;
import uz.klinika.user.User;
import uz.klinika.user.UserRepository;

import java.util.List;
import java.util.Locale;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class ReceptionService {

    private static final int SEARCH_LIMIT = 10;

    private final UserRepository userRepository;
    private final PatientContacts patientContacts;
    private final World world;
    private final PasswordEncoder passwordEncoder;

    /** Bemorni ism, email yoki telefon bo'yicha qidirish. */
    @Transactional(readOnly = true)
    public List<AdminUserResponse> searchPatients(String q) {
        if (q == null || q.trim().length() < 2) return List.of();
        String pattern = "%" + q.trim().toLowerCase(Locale.ROOT) + "%";
        // Demo registrator faqat demo bemorlarni, haqiqiysi faqat haqiqiylarni topadi
        return userRepository.searchInWorld(Role.PATIENT, world.demo(), pattern,
                        PageRequests.of(0, SEARCH_LIMIT, Sort.by("fullName")))
                .map(AdminUserResponse::from).getContent();
    }

    /**
     * Yangi bemor kartasi. Emaili bo'lmasa, ichki manzil yaratiladi (xat yuborilmaydi).
     * Parol tasodifiy: bemor saytga kirmoqchi bo'lsa, keyin o'z emaili bilan ro'yxatdan o'tadi.
     */
    @Transactional
    public AdminUserResponse createPatient(ReceptionPatientRequest req) {
        String email;
        if (req.email() == null || req.email().isBlank()) {
            email = "bemor-" + UUID.randomUUID().toString().substring(0, 12) + MailService.LOCAL_EMAIL_SUFFIX;
        } else {
            email = AuthService.normalize(req.email());
            if (userRepository.existsByEmail(email)) {
                throw new ConflictException("Bu email bilan bemor allaqachon mavjud. Qidiruvdan toping");
            }
        }
        // 16.13: telefon qat'iy tekshiriladi; shu raqamli bemor bo'lsa, yangisi ochilmaydi (qidiruvdan topiladi)
        String phone = patientContacts.phone(req.phone(), world.demo(), null);
        User user = new User(email, passwordEncoder.encode(UUID.randomUUID().toString()),
                PersonNames.clean(req.fullName()), phone, Role.PATIENT);
        user.setDemo(world.demo()); // demo registrator yozgan bemor demo dunyoda qoladi
        return AdminUserResponse.from(userRepository.save(user));
    }
}
