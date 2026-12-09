package uz.klinika;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.ActiveProfiles;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import uz.klinika.appointment.AppointmentService;
import uz.klinika.appointment.BookAppointmentRequest;
import uz.klinika.audit.AuditAction;
import uz.klinika.audit.AuditFilter;
import uz.klinika.audit.AuditService;
import uz.klinika.common.NotFoundException;
import uz.klinika.doctor.Doctor;
import uz.klinika.doctor.DoctorRepository;
import uz.klinika.reception.ReceptionService;
import uz.klinika.schedule.WorkingHours;
import uz.klinika.schedule.WorkingHoursRepository;
import uz.klinika.security.CurrentUser;
import uz.klinika.specialty.SpecialtyRepository;
import uz.klinika.user.Role;
import uz.klinika.user.User;
import uz.klinika.user.UserRepository;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** 16.3: demo va haqiqiy dunyo to'liq ajratilgan. */
@SpringBootTest
@ActiveProfiles("test")
@Testcontainers
class Stage163IntegrationTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    @Autowired UserRepository userRepository;
    @Autowired DoctorRepository doctorRepository;
    @Autowired SpecialtyRepository specialtyRepository;
    @Autowired WorkingHoursRepository workingHoursRepository;
    @Autowired AppointmentService appointmentService;
    @Autowired ReceptionService receptionService;
    @Autowired AuditService auditService;

    @AfterEach
    void signOut() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void demoAndRealPatientsBookOnlyDoctorsOfTheirOwnWorld() {
        Doctor realDoctor = doctor(false);
        Doctor demoDoctor = doctor(true);
        User realPatient = user(Role.PATIENT, false);
        User demoPatient = user(Role.PATIENT, true);
        var at = LocalDate.now().plusDays(2).atTime(10, 0);

        assertThatThrownBy(() -> appointmentService.book(demoPatient.getId(), new BookAppointmentRequest(realDoctor.getId(), null, null, at)))
                .isInstanceOf(NotFoundException.class);
        assertThatThrownBy(() -> appointmentService.book(realPatient.getId(), new BookAppointmentRequest(demoDoctor.getId(), null, null, at)))
                .isInstanceOf(NotFoundException.class);
        assertThat(appointmentService.book(demoPatient.getId(), new BookAppointmentRequest(demoDoctor.getId(), null, null, at)).id()).isNotNull();
        assertThat(appointmentService.book(realPatient.getId(), new BookAppointmentRequest(realDoctor.getId(), null, null, at)).id()).isNotNull();
    }

    @Test
    void demoReceptionistFindsAndCreatesOnlyDemoPatients() {
        String tag = "Izolyatsiya" + UUID.randomUUID().toString().substring(0, 6);
        User realPatient = userRepository.save(new User(unique("rp"), "x", tag + " Haqiqiy", null, Role.PATIENT));
        User demoPatient = new User(unique("dp"), "x", tag + " Demo", null, Role.PATIENT);
        demoPatient.setDemo(true);
        userRepository.save(demoPatient);

        signIn(user(Role.RECEPTIONIST, true));
        assertThat(receptionService.searchPatients(tag)).extracting("id").containsExactly(demoPatient.getId());
        var created = receptionService.createPatient(new uz.klinika.reception.ReceptionPatientRequest(tag + " Yangi", "+998 90 111 22 33", null));
        assertThat(userRepository.findById(created.id()).orElseThrow().isDemo()).isTrue();

        signIn(user(Role.RECEPTIONIST, false));
        assertThat(receptionService.searchPatients(tag)).extracting("id").containsExactly(realPatient.getId());
        // Haqiqiy registrator demo bemorni qabulga yoza olmaydi
        assertThatThrownBy(() -> appointmentService.bookByStaff(1L, demoPatient.getId(), null, doctor(true).getId(), null,
                LocalDate.now().plusDays(3).atTime(11, 0))).isInstanceOf(NotFoundException.class);
    }

    @Test
    void journalShowsEachWorldSeparately() {
        User demoActor = user(Role.RECEPTIONIST, true);
        User realActor = user(Role.RECEPTIONIST, false);
        signIn(demoActor);
        auditService.log(AuditAction.ACTION_OTHER, null, null, "PUT /api/me/lang");
        signIn(realActor);
        auditService.log(AuditAction.ACTION_OTHER, null, null, "PUT /api/me/lang");

        // Haqiqiy dunyo jurnali: demo amal yo'q
        List<Long> real = actors();
        assertThat(real).contains(realActor.getId()).doesNotContain(demoActor.getId());
        // Demo foydalanuvchi (va demo tanlagan admin) faqat demo jurnalni ko'radi
        signIn(demoActor);
        List<Long> demo = actors();
        assertThat(demo).contains(demoActor.getId()).doesNotContain(realActor.getId());
    }

    private List<Long> actors() {
        return auditService.search(new AuditFilter(AuditAction.ACTION_OTHER, null, null, null, null, null, null, null, null), 0, 200)
                .content().stream().map(e -> e.actorId()).toList();
    }

    private void signIn(User user) {
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(
                new CurrentUser(user.getId(), user.getEmail(), user.getRole()), null,
                List.of(new SimpleGrantedAuthority("ROLE_" + user.getRole().name()))));
    }

    private Doctor doctor(boolean demo) {
        User u = user(Role.DOCTOR, demo);
        Doctor d = new Doctor();
        d.setUser(u);
        d.setSpecialty(specialtyRepository.findAll().get(0));
        d.setSlotMinutes(30);
        d = doctorRepository.save(d);
        for (DayOfWeek day : DayOfWeek.values()) {
            workingHoursRepository.save(new WorkingHours(d, day, LocalTime.of(9, 0), LocalTime.of(18, 0)));
        }
        return d;
    }

    private User user(Role role, boolean demo) {
        User u = new User(unique(role.name().toLowerCase()), "x", (demo ? "Demo " : "") + role.name(), null, role);
        u.setDemo(demo);
        return userRepository.save(u);
    }

    private static String unique(String prefix) {
        return prefix + "-" + UUID.randomUUID() + "@test.uz";
    }
}
