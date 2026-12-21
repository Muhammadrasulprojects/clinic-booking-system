package uz.klinika.user;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import uz.klinika.common.FieldException;
import uz.klinika.common.Phones;

/**
 * Bemor telefoni qoidalari (16.13): har bir bemorda to'g'ri O'zbekiston raqami bo'lishi shart va bitta raqam
 * bitta bemor akkauntiga tegishli. Ro'yxatdan o'tish, registratura va profil shu yerdan foydalanadi.
 */
@Component
@RequiredArgsConstructor
public class PatientContacts {

    public static final String TAKEN = "Bu telefon raqami bilan bemor allaqachon ro'yxatdan o'tgan";

    private final UserRepository userRepository;

    /**
     * Toza "+998 90 123 45 67" ko'rinishi. Bo'sh, noto'g'ri yoki band raqam \u2014 telefon maydoni ostida xato.
     *
     * @param exceptId shu akkauntning o'zi (profilni tahrirlash, tasdiqlanmagan eski urinish); yangi bemor uchun null
     */
    public String phone(String raw, boolean demo, Long exceptId) {
        String pretty = Phones.normalize(raw, "phone", true);
        String digits = Phones.digits(pretty);
        if (userRepository.patientPhoneTaken(digits, digits.substring(3), demo, exceptId == null ? -1L : exceptId)) {
            throw new FieldException("phone", TAKEN);
        }
        return pretty;
    }
}
