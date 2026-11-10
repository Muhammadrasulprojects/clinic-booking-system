package uz.klinika.config;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import uz.klinika.doctor.Doctor;
import uz.klinika.doctor.DoctorRepository;
import uz.klinika.schedule.WorkingHours;
import uz.klinika.schedule.WorkingHoursRepository;
import uz.klinika.specialty.Specialty;
import uz.klinika.specialty.SpecialtyRepository;
import uz.klinika.user.Role;
import uz.klinika.user.User;
import uz.klinika.user.UserRepository;

import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.EnumSet;
import java.util.Locale;
import java.util.Set;

/**
 * Ilova ishga tushganda:
 * 1) admin akkaunti yo'q bo'lsa, yaratadi (parol bazaga BCrypt bilan yoziladi);
 * 2) app.init.demo-data=true va shifokorlar yo'q bo'lsa, 3 ta namunaviy shifokor qo'shadi.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class DataInitializer implements CommandLineRunner {

    private static final String DEMO_DOCTOR_PASSWORD = "Doctor12345";

    private final AppProperties props;
    private final UserRepository userRepository;
    private final DoctorRepository doctorRepository;
    private final SpecialtyRepository specialtyRepository;
    private final WorkingHoursRepository workingHoursRepository;
    private final PasswordEncoder passwordEncoder;

    @Override
    @Transactional
    public void run(String... args) {
        createAdminIfMissing();
        if (props.init().demoData() && doctorRepository.count() == 0) {
            createDemoDoctors();
        }
    }

    private void createAdminIfMissing() {
        String email = props.init().adminEmail().trim().toLowerCase(Locale.ROOT);
        if (userRepository.existsByEmail(email)) return;
        userRepository.save(new User(email, passwordEncoder.encode(props.init().adminPassword()),
                "Administrator", null, Role.ADMIN));
        log.info("Admin akkaunti yaratildi: {}", email);
    }

    private void createDemoDoctors() {
        Set<DayOfWeek> weekdays = EnumSet.range(DayOfWeek.MONDAY, DayOfWeek.FRIDAY);
        Set<DayOfWeek> withSaturday = EnumSet.range(DayOfWeek.MONDAY, DayOfWeek.SATURDAY);

        demoDoctor("aziz.karimov@klinika.uz", "Aziz Karimov", "Kardiolog", 12, 30,
                "Yurak-qon tomir kasalliklari bo'yicha mutaxassis.", weekdays);
        demoDoctor("malika.yusupova@klinika.uz", "Malika Yusupova", "Stomatolog", 8, 45,
                "Tish davolash va profilaktika.", withSaturday);
        demoDoctor("bobur.rahimov@klinika.uz", "Bobur Rahimov", "Terapevt", 5, 20,
                "Umumiy amaliyot shifokori.", weekdays);
        log.info("Demo shifokorlar qo'shildi (parol: {})", DEMO_DOCTOR_PASSWORD);
    }

    private void demoDoctor(String email, String name, String specialtyName, int experience, int slot,
                            String bio, Set<DayOfWeek> days) {
        Specialty specialty = specialtyRepository.findByNameIgnoreCase(specialtyName)
                .orElseGet(() -> specialtyRepository.save(new Specialty(specialtyName)));
        User user = userRepository.save(new User(email, passwordEncoder.encode(DEMO_DOCTOR_PASSWORD),
                name, "+998 90 123 45 67", Role.DOCTOR));

        Doctor doctor = new Doctor();
        doctor.setUser(user);
        doctor.setSpecialty(specialty);
        doctor.setExperienceYears(experience);
        doctor.setSlotMinutes(slot);
        doctor.setBio(bio);
        doctorRepository.save(doctor);

        for (DayOfWeek day : days) {
            LocalTime end = day == DayOfWeek.SATURDAY ? LocalTime.of(14, 0) : LocalTime.of(18, 0);
            workingHoursRepository.save(new WorkingHours(doctor, day, LocalTime.of(9, 0), end));
        }
    }
}
