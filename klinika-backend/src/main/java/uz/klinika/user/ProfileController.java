package uz.klinika.user;

import uz.klinika.common.DemoGuard;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import uz.klinika.cache.DoctorListCache;
import uz.klinika.common.NotFoundException;
import uz.klinika.common.PersonNames;
import uz.klinika.common.Phones;
import uz.klinika.security.CurrentUser;

/** Har qanday kirgan foydalanuvchi o'z profilini ko'radi va tahrirlaydi. */
@RestController
@RequestMapping("/api/me")
@RequiredArgsConstructor
public class ProfileController {

    private final UserRepository userRepository;
    private final DoctorListCache doctorListCache;
    private final PatientContacts patientContacts;

    @GetMapping
    @Transactional(readOnly = true)
    public UserResponse me(@AuthenticationPrincipal CurrentUser current) {
        return UserResponse.from(load(current.id()));
    }

    @PutMapping
    @Transactional
    public UserResponse update(@AuthenticationPrincipal CurrentUser current,
                               @Valid @RequestBody UpdateProfileRequest req) {
        User user = load(current.id());
        DemoGuard.deny(user); // demo shifokor ismini boshqa mehmonlar ham ko'radi
        if (user.getRole() == Role.PATIENT) {
            // 16.13: bemor ism-familiyasiz va to'g'ri telefonsiz qola olmaydi
            user.setFullName(PersonNames.normalize(req.fullName(), "fullName"));
            user.setPhone(patientContacts.phone(req.phone(), user.isDemo(), user.getId()));
        } else {
            user.setFullName(req.fullName().trim());
            user.setPhone(Phones.normalize(req.phone(), "phone", false));
        }
        doctorListCache.evict(); // shifokor o'z ismini o'zgartirsa, ochiq ro'yxat ham yangilansin
        return UserResponse.from(user);
    }

    /** Sayt tili almashtirilganda chaqiriladi: email va Telegram xabarlari shu tilda keladi. */
    @PutMapping("/lang")
    @Transactional
    public UserResponse setLang(@AuthenticationPrincipal CurrentUser current, @Valid @RequestBody LangRequest req) {
        User user = load(current.id());
        user.setLang(req.lang());
        return UserResponse.from(user);
    }

    private User load(Long id) {
        return userRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Foydalanuvchi topilmadi"));
    }
}
