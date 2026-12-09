package uz.klinika.config;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import uz.klinika.catalog.MedicalService;
import uz.klinika.catalog.MedicalServiceRepository;
import uz.klinika.doctor.Doctor;
import uz.klinika.doctor.DoctorRepository;
import uz.klinika.room.Room;
import uz.klinika.room.RoomRepository;
import uz.klinika.schedule.WorkingHours;
import uz.klinika.schedule.WorkingHoursRepository;
import uz.klinika.specialty.Specialty;
import uz.klinika.specialty.SpecialtyRepository;
import uz.klinika.user.Role;
import uz.klinika.user.User;
import uz.klinika.user.UserRepository;

import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

/**
 * Ilova ishga tushganda:
 * 1) admin akkaunti yo'q bo'lsa, yaratadi (parol bazaga BCrypt bilan yoziladi);
 * 2) app.init.demo-data=true va shifokorlar yo'q bo'lsa, 3 ta namunaviy shifokor qo'shadi.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class DataInitializer implements CommandLineRunner {

    // Demo akkauntlarga "Demo sifatida kirish" tugmasi bilan kiriladi; parollari faqat testlar va lokal ish uchun
    private static final String DEMO_DOCTOR_PASSWORD = "Doctor12345";
    private static final String DEMO_RECEPTIONIST_PASSWORD = "Reception12345";
    private static final String DEMO_LABORANT_PASSWORD = "Laborant12345";
    private static final String DEMO_CASHIER_PASSWORD = "Kassir12345";
    private static final String DEMO_WAREHOUSE_PASSWORD = "Ombor12345";
    /** Demo bo'lmagan namunaviy xodimlar (oddiy shifokorlar sifatida qoladi). */
    private static final List<String> SEEDED_STAFF = List.of("malika.yusupova@baxamed.uz", "bobur.rahimov@baxamed.uz");

    @Value("${app.env:dev}")
    private String env;

    /**
     * Admin o'z parolini unutsa: .env faylida RESET_ADMIN_PASSWORD=true qo'yib, konteynerni qayta ishga tushiradi.
     * Admin paroli .env dagi ADMIN_PASSWORD ga qaytadi, 2 bosqichli kirish o'chadi, barcha seanslar yopiladi va
     * birinchi kirishda yangi parol so'raladi. Keyin RESET_ADMIN_PASSWORD ni yana false qilish kerak.
     */
    @Value("${RESET_ADMIN_PASSWORD:false}")
    private boolean resetAdminPassword;
    private static final String DEMO_PATIENT_PASSWORD = "Patient12345";

    private final AppProperties props;
    private final UserRepository userRepository;
    private final DoctorRepository doctorRepository;
    private final SpecialtyRepository specialtyRepository;
    private final WorkingHoursRepository workingHoursRepository;
    private final MedicalServiceRepository medicalServiceRepository;
    private final RoomRepository roomRepository;
    private final PasswordEncoder passwordEncoder;

    @Override
    @Transactional
    public void run(String... args) {
        createAdminIfMissing();
        if (resetAdminPassword) {
            resetAdmin();
        }
        if (props.init().demoData()) {
            createDemoAccountIfMissing(Role.RECEPTIONIST, DEMO_RECEPTIONIST_PASSWORD, "+998 71 200 00 00");
            createDemoAccountIfMissing(Role.LABORANT, DEMO_LABORANT_PASSWORD, "+998 71 200 00 01");
            createDemoAccountIfMissing(Role.CASHIER, DEMO_CASHIER_PASSWORD, "+998 71 200 00 02");
            createDemoAccountIfMissing(Role.WAREHOUSE, DEMO_WAREHOUSE_PASSWORD, "+998 71 200 00 03");
            createDemoAccountIfMissing(Role.PATIENT, DEMO_PATIENT_PASSWORD, "+998 90 000 00 00");
            if (doctorRepository.count() == 0) {
                createDemoDoctors();
            }
        }
        lockSeededPasswords();
    }

    private void createAdminIfMissing() {
        String email = props.init().adminEmail().trim().toLowerCase(Locale.ROOT);
        if (userRepository.existsByEmail(email)) return;
        userRepository.save(new User(email, passwordEncoder.encode(props.init().adminPassword()),
                "Administrator", null, Role.ADMIN));
        log.info("Admin akkaunti yaratildi: {}", email);
    }

    /**
     * To'rtta demo akkaunt (bemor, registrator, laborant; shifokor createDemoDoctors'da). Faqat ular demo:
     * "Demo sifatida kirish" tugmalari shularga kiradi.
     */
    private void createDemoAccountIfMissing(Role role, String password, String phone) {
        String email = DemoAccounts.BY_ROLE.get(role);
        if (userRepository.existsByEmail(email)) return;
        userRepository.save(demo(new User(email, passwordEncoder.encode(password), DemoAccounts.NAMES.get(role), phone, role)));
        log.info("Demo akkaunt qo'shildi: {} ({})", DemoAccounts.NAMES.get(role), email);
    }

    private void resetAdmin() {
        String email = props.init().adminEmail().trim().toLowerCase(Locale.ROOT);
        userRepository.findByEmail(email).ifPresent(admin -> {
            admin.setPasswordHash(passwordEncoder.encode(props.init().adminPassword()));
            admin.setTotpEnabled(false);
            admin.setTotpSecret(null);
            admin.setRecoveryCodes(null);
            admin.setEnabled(true);
            admin.setMustChangePassword(true);
            admin.setTokensValidAfter(java.time.LocalDateTime.now());
            log.warn("RESET_ADMIN_PASSWORD: {} paroli .env dagi ADMIN_PASSWORD ga qaytarildi, 2FA o'chirildi. "
                    + "Kirgandan keyin .env da RESET_ADMIN_PASSWORD=false qiling va qayta ishga tushiring.", email);
        });
    }

    /**
     * Serverda (APP_ENV=production) demo bo'lmagan namunaviy shifokorlarning paroli kodda ochiq turibdi:
     * uni tasodifiy parolga almashtiramiz. Kerak bo'lsa, admin ularga "Vaqtinchalik parol" beradi.
     */
    private void lockSeededPasswords() {
        if (!"production".equalsIgnoreCase(env)) return;
        for (String email : SEEDED_STAFF) {
            userRepository.findByEmail(email)
                    .filter(u -> !u.isDemo() && passwordEncoder.matches(DEMO_DOCTOR_PASSWORD, u.getPasswordHash()))
                    .ifPresent(u -> {
                        u.setPasswordHash(passwordEncoder.encode(UUID.randomUUID().toString()));
                        u.setMustChangePassword(true);
                        log.info("{}: kodda yozilgan parol o'chirildi (admin vaqtinchalik parol berishi mumkin)", email);
                    });
        }
    }

    private static User demo(User user) {
        user.setDemo(true);
        return user;
    }

    private void createDemoDoctors() {
        Set<DayOfWeek> weekdays = EnumSet.range(DayOfWeek.MONDAY, DayOfWeek.FRIDAY);
        Set<DayOfWeek> withSaturday = EnumSet.range(DayOfWeek.MONDAY, DayOfWeek.SATURDAY);

        Doctor cardiologist = demoDoctor(DemoAccounts.DOCTOR, DemoAccounts.NAMES.get(Role.DOCTOR), "Kardiolog", 12, 30, "204",
                "Yurak-qon tomir kasalliklari bo'yicha mutaxassis.", weekdays);
        demoService(cardiologist, "Konsultatsiya", 30, 200_000);
        demoService(cardiologist, "EKG", 30, 90_000);
        demoService(cardiologist, "Yurak UZI (ExoKG)", 60, 280_000);

        Doctor dentist = demoDoctor("malika.yusupova@baxamed.uz", "Malika Yusupova", "Stomatolog", 8, 45, "112",
                "Tish davolash va profilaktika.", withSaturday);
        demoService(dentist, "Konsultatsiya", 45, 100_000);
        demoService(dentist, "Tishni plombalash", 90, 450_000);

        Doctor therapist = demoDoctor("bobur.rahimov@baxamed.uz", "Bobur Rahimov", "Terapevt", 5, 20, "101",
                "Umumiy amaliyot shifokori.", weekdays);
        demoService(therapist, "Konsultatsiya", 20, 120_000);
        log.info("Demo shifokorlar qo'shildi (parol: {})", DEMO_DOCTOR_PASSWORD);
    }

    private void demoService(Doctor doctor, String name, int minutes, long price) {
        medicalServiceRepository.save(new MedicalService(doctor, name, minutes, BigDecimal.valueOf(price)));
    }

    private Doctor demoDoctor(String email, String name, String specialtyName, int experience, int slot,
                              String room, String bio, Set<DayOfWeek> days) {
        Specialty specialty = specialtyRepository.findByNameIgnoreCase(specialtyName)
                .orElseGet(() -> specialtyRepository.save(new Specialty(specialtyName)));
        User created = new User(email, passwordEncoder.encode(DEMO_DOCTOR_PASSWORD), name, "+998 90 123 45 67", Role.DOCTOR);
        User user = userRepository.save(DemoAccounts.DOCTOR.equals(email) ? demo(created) : created);

        Doctor doctor = new Doctor();
        doctor.setUser(user);
        doctor.setSpecialty(specialty);
        doctor.setExperienceYears(experience);
        doctor.setSlotMinutes(slot);
        doctor.setBio(bio);
        doctor.setRoom(roomRepository.findByNameIgnoreCase(room)
                .orElseGet(() -> roomRepository.save(new Room(room, null))));
        doctorRepository.save(doctor);

        for (DayOfWeek day : days) {
            LocalTime end = day == DayOfWeek.SATURDAY ? LocalTime.of(14, 0) : LocalTime.of(18, 0);
            workingHoursRepository.save(new WorkingHours(doctor, day, LocalTime.of(9, 0), end));
        }
        return doctor;
    }
}
