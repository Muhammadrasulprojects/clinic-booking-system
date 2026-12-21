package uz.klinika;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import uz.klinika.auth.AuthResponse;
import uz.klinika.auth.AuthService;
import uz.klinika.auth.RegisterRequest;
import uz.klinika.common.BadRequestException;
import uz.klinika.common.FieldException;
import uz.klinika.common.World;
import uz.klinika.doctor.Doctor;
import uz.klinika.doctor.DoctorPhotoService;
import uz.klinika.doctor.DoctorRepository;
import uz.klinika.doctor.DoctorResponse;
import uz.klinika.doctor.DoctorService;
import uz.klinika.doctor.UpdateDoctorRequest;
import uz.klinika.errorlog.ErrorLogService;
import uz.klinika.notification.MailSettingsService;
import uz.klinika.security.CurrentUser;
import uz.klinika.session.ClientInfo;
import uz.klinika.specialty.SpecialtyRepository;
import uz.klinika.storage.FileStorage;
import uz.klinika.storage.StorageException;
import uz.klinika.user.Role;
import uz.klinika.user.User;
import uz.klinika.user.UserRepository;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 16.9/16.10: 1) email sozlamasi (admin panelidan); pochta serveri ishlamasa ham bemor ro'yxatdan o'ta oladi;
 * 2) ro'yxatdan o'tish formasidagi maydon xatolari (zaif parol, noto'g'ri taklif kodi);
 * 3) shifokor rasmini yuklash; 4) world_* ko'rinishlari jadvallardagi barcha ustunlarni ko'radi.
 *
 * Pochta serveri ataylab yopiq portga qaratilgan (127.0.0.1:1): ulanish darhol rad etiladi.
 */
@SpringBootTest(properties = {"app.auth.verify-email=true", "app.mail.enabled=true",
        "spring.mail.host=127.0.0.1", "spring.mail.port=1"})
@ActiveProfiles("test")
@Testcontainers
class Stage169IntegrationTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    @Autowired AuthService authService;
    @Autowired MailSettingsService mailSettings;
    @Autowired ErrorLogService errorLog;
    @Autowired UserRepository userRepository;
    @Autowired DoctorRepository doctorRepository;
    @Autowired SpecialtyRepository specialtyRepository;
    @Autowired DoctorPhotoService photoService;
    @Autowired DoctorService doctorService;
    @Autowired FileStorage storage;
    @Autowired JdbcTemplate jdbc;
    @Autowired World world;
    @Autowired PlatformTransactionManager txManager;

    @AfterEach
    void cleanUp() {
        SecurityContextHolder.clearContext();
        mailSettings.resetToEnv();
    }

    @Test
    void brokenMailServerStillLetsThePatientSignUp() {
        String email = unique("bemor");
        assertThat(mailSettings.ready()).isTrue();
        // 16.10: kod yuborilmadi, lekin bemor kutib qolmaydi: akkaunt darhol ochiladi va tizimga kiradi
        AuthResponse res = authService.register(new RegisterRequest(email, "Yaxshi-Parol-2026", "Ali Valiyev", TestPhones.next(), "uz"),
                ClientInfo.unknown()).body();
        assertThat(res.token()).isNotBlank();
        assertThat(res.verifyEmail()).isNull();
        assertThat(userRepository.findByEmail(email).orElseThrow().isEmailVerified()).isTrue();
        // Admin sababini ko'radi: sahifada oxirgi xato, jurnalda bitta yozuv
        assertThat(mailSettings.view().lastFailure()).isNotNull();
        assertThat(mailSettings.view().lastFailure().message()).contains("ulanib bo'lmadi");
        assertThat(errorLog.list(false)).anyMatch(e -> e.message().startsWith("Email yuborilmadi:"));
    }

    @Test
    void formErrorsPointAtTheField() {
        assertThatThrownBy(() -> authService.register(new RegisterRequest(unique("b"), "12345678", "Ali Valiyev", null, "uz"),
                ClientInfo.unknown()))
                .isInstanceOfSatisfying(FieldException.class, e -> assertThat(e.getField()).isEqualTo("password"));
        assertThatThrownBy(() -> authService.register(new RegisterRequest(unique("b"), "Yaxshi-Parol-2026", "Ali Valiyev", null,
                "uz", "YOQKOD99"), ClientInfo.unknown()))
                .isInstanceOfSatisfying(FieldException.class, e -> assertThat(e.getField()).isEqualTo("referralCode"));
    }

    @Test
    void patientPhoneMustBeValidAndBelongToOnePatient() {
        // 16.13: telefon majburiy, faqat to'g'ri O'zbekiston raqami; bitta raqam — bitta bemor
        for (String bad : new String[]{null, " ", "12345", "+998 12 345 67 89", "+998 90 000 00 00", "+7 916 123 45 67",
                "+998 90 12a 45 67"}) {
            assertThatThrownBy(() -> authService.register(
                    new RegisterRequest(unique("p"), "Yaxshi-Parol-2026", "Ali Valiyev", bad, "uz"), ClientInfo.unknown()))
                    .isInstanceOfSatisfying(FieldException.class, e -> assertThat(e.getField()).isEqualTo("phone"));
        }
        String phone = TestPhones.next();
        String compact = phone.replace(" ", "").substring(4); // +998 siz yozilgan shu raqam: "901234567"
        String email = unique("p");
        authService.register(new RegisterRequest(email, "Yaxshi-Parol-2026", "Ali Valiyev", compact, "uz"), ClientInfo.unknown());
        assertThat(userRepository.findByEmail(email).orElseThrow().getPhone()).isEqualTo(phone); // bazada yagona ko'rinish
        assertThatThrownBy(() -> authService.register(
                new RegisterRequest(unique("p"), "Yaxshi-Parol-2026", "Vali Aliyev", phone, "uz"), ClientInfo.unknown()))
                .isInstanceOfSatisfying(FieldException.class,
                        e -> assertThat(e.getMessage()).isEqualTo(uz.klinika.user.PatientContacts.TAKEN));
    }

    @Test
    void adminPanelSettingsWinOverEnvAndKeepThePasswordSecret() {
        signIn(user(Role.ADMIN));
        mailSettings.save(new MailSettingsService.Input(true, "smtp.gmail.com", 587, MailSettingsService.Security.STARTTLS,
                "klinika@gmail.com", "abcd efgh ijkl mnop", "BaxaMed", "no-reply@baxamed.uz"), null);
        MailSettingsService.Settings s = mailSettings.current();
        assertThat(s.source()).isEqualTo("admin");
        assertThat(s.password()).isEqualTo("abcdefghijklmnop");     // Gmail ilova parolidagi probellar olib tashlanadi
        assertThat(s.fromAddress()).isEqualTo("klinika@gmail.com"); // Gmail boshqa manzildan yuborishga yo'l qo'ymaydi
        String stored = jdbc.queryForObject("SELECT value FROM app_settings WHERE key = 'mail'", String.class);
        assertThat(stored).doesNotContain("abcdefghijklmnop").doesNotContain("abcd efgh");
        assertThat(mailSettings.view().passwordSet()).isTrue();

        // Parol bo'sh yuborilsa, avvalgisi qoladi
        mailSettings.save(new MailSettingsService.Input(true, "smtp.gmail.com", 465, MailSettingsService.Security.SSL,
                "klinika@gmail.com", "", "BaxaMed", null), null);
        assertThat(mailSettings.current().password()).isEqualTo("abcdefghijklmnop");

        // O'chirilsa: "Parolni unutdim" sahifasi buni biladi, ro'yxatdan o'tish esa kodsiz ochiq qoladi
        mailSettings.save(new MailSettingsService.Input(false, "smtp.gmail.com", 465, MailSettingsService.Security.SSL,
                "klinika@gmail.com", "", "BaxaMed", null), null);
        assertThat(authService.recoveryOptions().email()).isFalse();
        assertThat(authService.recoveryOptions().registration()).isTrue();
        AuthResponse open = authService.register(new RegisterRequest(unique("b"), "Yaxshi-Parol-2026", "Ali", TestPhones.next(), "uz"),
                ClientInfo.unknown()).body();
        assertThat(open.token()).isNotBlank();

        // "Standartga qaytarish": yana .env dagi sozlama
        mailSettings.resetToEnv();
        assertThat(mailSettings.current().source()).isEqualTo("env");
        assertThat(authService.recoveryOptions().email()).isTrue();
    }

    @Test
    void testButtonExplainsTheProblemInPlainWords() {
        MailSettingsService.TestResult r = mailSettings.test(new MailSettingsService.Input(true, "127.0.0.1", 1,
                MailSettingsService.Security.NONE, "", "", "BaxaMed", "no-reply@baxamed.uz"), "admin@test.uz", "s", "b");
        assertThat(r.ok()).isFalse();
        assertThat(r.message()).contains("ulanib bo'lmadi");
        assertThat(r.detail()).isNotBlank();
    }

    @Test
    void worldViewsSeeEveryColumnOfTheirTables() {
        List<Map<String, Object>> rows = jdbc.queryForList("""
                SELECT v.table_schema AS s, v.table_name AS t FROM information_schema.views v
                WHERE v.table_schema IN ('world_real', 'world_demo')""");
        assertThat(rows).hasSizeGreaterThanOrEqualTo(24);
        for (Map<String, Object> r : rows) {
            Set<String> view = columns((String) r.get("s"), (String) r.get("t"));
            Set<String> table = columns("public", (String) r.get("t"));
            assertThat(view).as(r.get("s") + "." + r.get("t")).isEqualTo(table);
        }
        // Avval hisobot tranzaksiyasida foydalanuvchini o'qish "email_verified does not exist" bilan yiqilardi
        User u = user(Role.PATIENT);
        Boolean verified = new TransactionTemplate(txManager).execute(tx -> {
            world.enterReports();
            return userRepository.findById(u.getId()).orElseThrow().isEmailVerified();
        });
        assertThat(verified).isTrue();
    }

    @Test
    void adminUploadsReplacesAndRemovesADoctorPhoto() {
        signIn(user(Role.ADMIN));
        Doctor d = doctor();
        byte[] png = {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A, 1, 2, 3, 4};
        DoctorResponse first = photoService.upload(d.getId(), new MockMultipartFile("file", "a.png", "image/png", png));
        assertThat(first.photoUrl()).startsWith("/api/doctors/" + d.getId() + "/photo?v=");
        DoctorPhotoService.Photo photo = photoService.load(d.getId());
        assertThat(photo.data()).isEqualTo(png);
        assertThat(photo.contentType()).isEqualTo("image/png");
        assertThat(first.photoUrl()).endsWith(photo.version());
        String firstKey = doctorRepository.findById(d.getId()).orElseThrow().getPhotoKey();

        // Yangi rasm: manzil o'zgaradi (kesh yangilanadi), eski fayl o'chadi
        byte[] jpg = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 9, 9, 9};
        DoctorResponse second = photoService.upload(d.getId(), new MockMultipartFile("file", "b.jpg", "image/jpeg", jpg));
        assertThat(second.photoUrl()).isNotEqualTo(first.photoUrl());
        assertThatThrownBy(() -> storage.get(firstKey)).isInstanceOf(StorageException.class);

        // Rasm emas (masalan, .exe yoki .svg): rad etiladi
        assertThatThrownBy(() -> photoService.upload(d.getId(),
                new MockMultipartFile("file", "x.jpg", "image/jpeg", "<svg onload=alert(1)>".getBytes())))
                .isInstanceOf(BadRequestException.class);

        // Formada rasm manzili o'zgarmasa (oddiy tahrir), yuklangan rasm joyida qoladi
        DoctorResponse current = doctorService.update(d.getId(), new UpdateDoctorRequest(d.getUser().getFullName(), null,
                d.getSpecialty().getId(), null, 5, second.photoUrl(), 30, null));
        assertThat(current.photoUrl()).isEqualTo(second.photoUrl());
        assertThat(photoService.load(d.getId()).data()).isEqualTo(jpg);

        photoService.remove(d.getId());
        assertThat(doctorRepository.findById(d.getId()).orElseThrow().getPhotoUrl()).isNull();
        assertThatThrownBy(() -> photoService.load(d.getId())).isInstanceOf(uz.klinika.common.NotFoundException.class);
    }

    private Set<String> columns(String schema, String table) {
        return jdbc.queryForList("SELECT column_name FROM information_schema.columns WHERE table_schema = ? AND table_name = ?",
                String.class, schema, table).stream().collect(Collectors.toSet());
    }

    private void signIn(User user) {
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(
                new CurrentUser(user.getId(), user.getEmail(), user.getRole()), null,
                List.of(new SimpleGrantedAuthority("ROLE_" + user.getRole().name()))));
    }

    private Doctor doctor() {
        Doctor d = new Doctor();
        d.setUser(user(Role.DOCTOR));
        d.setSpecialty(specialtyRepository.findAll().get(0));
        d.setSlotMinutes(30);
        return doctorRepository.save(d);
    }

    private User user(Role role) {
        return userRepository.save(new User(unique(role.name().toLowerCase()), "x", "Test " + role.name(), null, role));
    }

    private static String unique(String prefix) {
        return prefix + "-" + UUID.randomUUID() + "@test.uz";
    }
}
