package uz.klinika;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import uz.klinika.appointment.Appointment;
import uz.klinika.appointment.AppointmentRepository;
import uz.klinika.audit.AuditAction;
import uz.klinika.audit.AuditFilter;
import uz.klinika.audit.AuditService;
import uz.klinika.auth.AuthDtos;
import uz.klinika.auth.AuthService;
import uz.klinika.auth.LoginRequest;
import uz.klinika.auth.TwoFactorService;
import uz.klinika.common.BadRequestException;
import uz.klinika.doctor.Doctor;
import uz.klinika.doctor.DoctorRepository;
import uz.klinika.portal.CalendarService;
import uz.klinika.portal.MedicalSummaryService;
import uz.klinika.security.AuthState;
import uz.klinika.security.SecretBox;
import uz.klinika.security.Totp;
import uz.klinika.session.ClientInfo;
import uz.klinika.session.SessionRetryException;
import uz.klinika.specialty.SpecialtyRepository;
import uz.klinika.user.AdminUserService;
import uz.klinika.user.Permission;
import uz.klinika.user.PermissionsResponse;
import uz.klinika.user.Role;
import uz.klinika.user.User;
import uz.klinika.user.UserRepository;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** 9-bosqich: seanslar, 2FA, parol, ruxsatlar, audit filtrlari, kalendar va tibbiy ko'chirma. Docker kerak. */
@SpringBootTest
@ActiveProfiles("test")
@Testcontainers
class Stage9IntegrationTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    static final ClientInfo BROWSER = new ClientInfo("10.0.0.5",
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 Chrome/131.0 Safari/537.36");
    static final String PASSWORD = "Bahor2026kun";

    @Autowired AuthService authService;
    @Autowired TwoFactorService twoFactorService;
    @Autowired AdminUserService adminUserService;
    @Autowired AuditService auditService;
    @Autowired CalendarService calendarService;
    @Autowired MedicalSummaryService medicalSummaryService;
    @Autowired UserRepository userRepository;
    @Autowired DoctorRepository doctorRepository;
    @Autowired SpecialtyRepository specialtyRepository;
    @Autowired AppointmentRepository appointmentRepository;
    @Autowired PasswordEncoder passwordEncoder;
    @Autowired SecretBox secretBox;
    @Autowired Clock clock;

    User patient;

    @BeforeEach
    void setUp() {
        patient = userRepository.save(new User(unique("p"), passwordEncoder.encode(PASSWORD), "Sinov Bemor", null, Role.PATIENT));
    }

    @Test
    void refreshTokenRotatesAndOldTokenReuseClosesTheSession() {
        AuthService.Result login = authService.login(new LoginRequest(patient.getEmail(), PASSWORD, true), BROWSER);
        assertThat(login.body().token()).isNotBlank();
        String first = login.session().token();

        AuthService.Result refreshed = authService.refresh(first, BROWSER);
        String second = refreshed.session().token();
        assertThat(second).isNotEqualTo(first);
        assertThat(refreshed.body().user().email()).isEqualTo(patient.getEmail());

        // Eski token darhol qayta kelsa: ikkinchi tab (seans yopilmaydi, brauzer qayta urinadi)
        assertThatThrownBy(() -> authService.refresh(first, BROWSER)).isInstanceOf(SessionRetryException.class);
        // Yangi token ishlaydi
        String third = authService.refresh(second, BROWSER).session().token();
        assertThat(authService.refresh(third, BROWSER).session().token()).isNotBlank();
    }

    @Test
    void wrongPasswordIsAuditedEvenThoughLoginFails() {
        assertThatThrownBy(() -> authService.login(new LoginRequest(patient.getEmail(), "Notogri123", true), BROWSER))
                .isInstanceOf(BadCredentialsException.class);
        var page = auditService.search(new AuditFilter(AuditAction.LOGIN_FAILED, null, null, patient.getId(),
                null, null, null, null, null), 0, 10);
        assertThat(page.content()).isNotEmpty();
        assertThat(page.content().get(0).ip()).isNull(); // HTTP so'rovidan tashqarida IP yo'q
    }

    @Test
    void twoFactorLoginRequiresCodeAndRecoveryCodeWorksOnce() {
        TwoFactorService.Setup setup = twoFactorService.setup(patient.getId());
        String secret = setup.secret().replace(" ", "");
        assertThat(setup.qrSvg()).startsWith("<svg");
        List<String> recovery = twoFactorService.enable(patient.getId(), Totp.codeAt(secret, clock.instant().getEpochSecond()));
        assertThat(recovery).hasSize(10);
        assertThat(secretBox.decrypt(userRepository.findById(patient.getId()).orElseThrow().getTotpSecret())).isEqualTo(secret);

        AuthService.Result step1 = authService.login(new LoginRequest(patient.getEmail(), PASSWORD, false), BROWSER);
        assertThat(step1.body().twoFactorRequired()).isTrue();
        assertThat(step1.body().token()).isNull();
        assertThat(step1.session()).isNull();

        assertThatThrownBy(() -> authService.loginTwoFactor(
                new AuthDtos.TwoFactorLoginRequest(step1.body().challenge(), "000000"), BROWSER))
                .isInstanceOf(BadCredentialsException.class);

        AuthService.Result step2 = authService.loginTwoFactor(
                new AuthDtos.TwoFactorLoginRequest(step1.body().challenge(), recovery.get(0)), BROWSER);
        assertThat(step2.body().token()).isNotBlank();
        assertThat(step2.session().session().isRemember()).isFalse();

        // Zaxira kod bir martalik
        AuthService.Result again = authService.login(new LoginRequest(patient.getEmail(), PASSWORD, true), BROWSER);
        assertThatThrownBy(() -> authService.loginTwoFactor(
                new AuthDtos.TwoFactorLoginRequest(again.body().challenge(), recovery.get(0)), BROWSER))
                .isInstanceOf(BadCredentialsException.class);
    }

    @Test
    void changingPasswordInvalidatesOldTokensAndSessions() {
        AuthService.Result login = authService.login(new LoginRequest(patient.getEmail(), PASSWORD, true), BROWSER);
        assertThatThrownBy(() -> authService.changePassword(patient.getId(),
                new AuthDtos.ChangePasswordRequest(PASSWORD, "12345678"), BROWSER)).isInstanceOf(BadRequestException.class);

        AuthService.Result changed = authService.changePassword(patient.getId(),
                new AuthDtos.ChangePasswordRequest(PASSWORD, "Yangi2026parol"), BROWSER);
        assertThat(changed.session()).isNotNull();
        // Eski seans endi ishlamaydi, access tokenlar ham shu vaqtdan oldingilari bekor
        assertThatThrownBy(() -> authService.refresh(login.session().token(), BROWSER))
                .isInstanceOf(BadCredentialsException.class);
        AuthState state = userRepository.findAuthState(patient.getId()).orElseThrow();
        assertThat(state.tokensValidAfter()).isNotNull();
        assertThat(authService.login(new LoginRequest(patient.getEmail(), "Yangi2026parol", true), BROWSER).body().token())
                .isNotBlank();
    }

    @Test
    void adminRestrictsReceptionistPermissionsAndItIsAudited() {
        User receptionist = userRepository.save(new User(unique("r"), "x", "Kassir", null, Role.RECEPTIONIST));
        PermissionsResponse before = adminUserService.permissions(receptionist.getId());
        assertThat(before.custom()).isFalse();
        assertThat(before.items()).extracting(PermissionsResponse.Item::permission).contains(Permission.REPORTS);

        PermissionsResponse after = adminUserService.setPermissions(receptionist.getId(),
                List.of(Permission.APPOINTMENTS, Permission.CASH, Permission.REPORTS));
        assertThat(after.custom()).isTrue();
        AuthState state = userRepository.findAuthState(receptionist.getId()).orElseThrow();
        assertThat(Permission.effective(state.role(), state.permissions()))
                .containsExactlyInAnyOrder(Permission.APPOINTMENTS, Permission.CASH, Permission.REPORTS);

        // Standartga qaytarish
        assertThat(adminUserService.setPermissions(receptionist.getId(), null).custom()).isFalse();
        assertThat(auditService.search(new AuditFilter(null, AuditAction.Category.SECURITY, null, null, null, "user",
                receptionist.getId(), null, null), 0, 10).content())
                .anyMatch(e -> e.action() == AuditAction.PERMISSIONS_CHANGED);
        assertThatThrownBy(() -> adminUserService.permissions(patient.getId())).isInstanceOf(BadRequestException.class);
    }

    @Test
    void calendarFeedListsUpcomingAppointmentsAndSummaryPdfIsBuilt() {
        User doctorUser = userRepository.save(new User(unique("d"), "x", "Aziz Karimov", null, Role.DOCTOR));
        Doctor doctor = new Doctor();
        doctor.setUser(doctorUser);
        doctor.setSpecialty(specialtyRepository.findAll().get(0));
        doctor.setSlotMinutes(30);
        doctor = doctorRepository.save(doctor);
        LocalDateTime start = LocalDateTime.now(clock).plusDays(2).withHour(10).withMinute(0).withSecond(0).withNano(0);
        Appointment a = appointmentRepository.save(new Appointment(patient, doctor, start, start.plusMinutes(30)));

        assertThat(calendarService.subscription(patient.getId()).url()).isNull();
        String url = calendarService.regenerate(patient.getId()).url();
        String token = url.substring(url.lastIndexOf('/') + 1).replace(".ics", "");
        String feed = calendarService.feed(token);
        assertThat(feed).contains("UID:appointment-" + a.getId() + "@baxamed.uz", "BEGIN:VALARM");
        assertThat(calendarService.appointmentIcs(patient.getId(), a.getId())).contains("BEGIN:VEVENT");

        // Yangilangan havoladan keyin eskisi ishlamaydi
        calendarService.regenerate(patient.getId());
        assertThatThrownBy(() -> calendarService.feed(token)).hasMessageContaining("topilmadi");

        byte[] pdf = medicalSummaryService.build(patient.getId(), null, null, null, true);
        assertThat(new String(pdf, 0, 5, StandardCharsets.US_ASCII)).isEqualTo("%PDF-");
    }

    private static String unique(String prefix) {
        return prefix + "-" + UUID.randomUUID() + "@test.uz";
    }
}
