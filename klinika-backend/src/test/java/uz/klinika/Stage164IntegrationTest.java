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
import uz.klinika.audit.AuditAction;
import uz.klinika.audit.AuditFilter;
import uz.klinika.family.FamilyMemberRequest;
import uz.klinika.family.FamilyService;
import uz.klinika.family.Relation;
import uz.klinika.patientcard.PatientCardService;
import uz.klinika.audit.AuditService;
import uz.klinika.common.NotFoundException;
import uz.klinika.doctor.Doctor;
import uz.klinika.doctor.DoctorRepository;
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

/** 16.4: bemor kartasi barcha xodimlarga ko'rinadi (jurnalga yoziladi); registrator oila a'zosini qo'shib, qabulga yozadi. */
@SpringBootTest
@ActiveProfiles("test")
@Testcontainers
class Stage164IntegrationTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    @Autowired UserRepository userRepository;
    @Autowired DoctorRepository doctorRepository;
    @Autowired SpecialtyRepository specialtyRepository;
    @Autowired WorkingHoursRepository workingHoursRepository;
    @Autowired AppointmentService appointmentService;
    @Autowired FamilyService familyService;
    @Autowired PatientCardService cardService;
    @Autowired AuditService auditService;

    @AfterEach
    void signOut() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void everyStaffRoleOpensThePatientCardAndItIsLogged() {
        User patient = user(Role.PATIENT, false);
        for (Role role : List.of(Role.DOCTOR, Role.RECEPTIONIST, Role.LABORANT, Role.ADMIN)) {
            User staff = user(role, false);
            signIn(staff);
            assertThat(cardService.card(patient.getId(), null).patient().id()).isEqualTo(patient.getId());
            assertThat(auditService.search(new AuditFilter(AuditAction.RECORD_HISTORY_VIEWED, null, null, null, null, null, null, null, null), 0, 500)
                    .content().stream().anyMatch(e -> staff.getId().equals(e.actorId()))).isTrue();
        }
        // Demo xodim haqiqiy bemor kartasini ocha olmaydi
        signIn(user(Role.RECEPTIONIST, true));
        assertThatThrownBy(() -> cardService.card(patient.getId(), null)).isInstanceOf(NotFoundException.class);
    }

    @Test
    void receptionistAddsFamilyMemberAndBooksForThem() {
        User patient = user(Role.PATIENT, false);
        Doctor doctor = doctor(false);
        User receptionist = user(Role.RECEPTIONIST, false);
        signIn(receptionist);

        var child = familyService.createByStaff(patient.getId(),
                new FamilyMemberRequest("Bola Testov", LocalDate.now().minusYears(6), Relation.CHILD));
        assertThat(familyService.listForStaff(patient.getId())).extracting("id").containsExactly(child.id());

        var booked = appointmentService.bookByStaff(receptionist.getId(), patient.getId(), child.id(), doctor.getId(), null,
                LocalDate.now().plusDays(2).atTime(10, 0));
        assertThat(booked.familyMemberId()).isEqualTo(child.id());

        // Bolaning kartasida shu qabul bor, egasinikida yo'q
        assertThat(cardService.card(patient.getId(), child.id()).appointments()).extracting("id").containsExactly(booked.id());
        assertThat(cardService.card(patient.getId(), null).appointments()).isEmpty();

        // Boshqa bemorning a'zosi bilan yozib bo'lmaydi
        User other = user(Role.PATIENT, false);
        assertThatThrownBy(() -> appointmentService.bookByStaff(receptionist.getId(), other.getId(), child.id(), doctor.getId(), null,
                LocalDate.now().plusDays(3).atTime(10, 0))).isInstanceOf(NotFoundException.class);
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
