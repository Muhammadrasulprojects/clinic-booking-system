package uz.klinika;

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
import uz.klinika.audit.AuditAction;
import uz.klinika.audit.AuditFilter;
import uz.klinika.audit.AuditService;
import uz.klinika.auth.AuthDtos;
import uz.klinika.auth.AuthService;
import uz.klinika.auth.LoginRequest;
import uz.klinika.auth.TwoFactorService;
import uz.klinika.common.BadRequestException;
import uz.klinika.common.ForbiddenException;
import uz.klinika.common.NotFoundException;
import uz.klinika.session.ClientInfo;
import uz.klinika.user.AdminUserService;
import uz.klinika.user.Role;
import uz.klinika.user.User;
import uz.klinika.user.UserRepository;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** 16.1: admin beradigan vaqtinchalik parol va demo akkauntlar himoyasi. */
@SpringBootTest
@org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc
@ActiveProfiles("test")
@Testcontainers
class Stage16IntegrationTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    static final ClientInfo BROWSER = new ClientInfo("10.0.0.7", "Mozilla/5.0 Chrome/131.0");
    static final String PASSWORD = "Bahor2026kun";

    @Autowired AuthService authService;
    @Autowired AdminUserService adminUserService;
    @Autowired TwoFactorService twoFactorService;
    @Autowired AuditService auditService;
    @Autowired UserRepository userRepository;
    @Autowired PasswordEncoder passwordEncoder;
    @Autowired org.springframework.test.web.servlet.MockMvc mockMvc;

    @Test
    void everySuccessfulChangeReachesTheJournalButNotTwice() throws Exception {
        User patient = userRepository.save(new User(unique("p"), passwordEncoder.encode(PASSWORD), "Bemor", null, Role.PATIENT));
        String token = authService.login(new LoginRequest(patient.getEmail(), PASSWORD, true), BROWSER).body().token();

        // Tilni almashtirish: o'z jurnal yozuvi yo'q, lekin jurnalga tushishi kerak
        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put("/api/me/lang")
                        .header("Authorization", "Bearer " + token)
                        .contentType(org.springframework.http.MediaType.APPLICATION_JSON).content("{\"lang\":\"ru\"}"))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isOk());
        var other = auditService.search(new AuditFilter(AuditAction.ACTION_OTHER, null, null, null,
                null, null, null, null, null), 0, 50).content();
        assertThat(other).anyMatch(e -> patient.getId().equals(e.actorId()) && "PUT /api/me/lang".equals(e.details()));

        // Xato so'rov (400) yozilmaydi
        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put("/api/me/lang")
                        .header("Authorization", "Bearer " + token)
                        .contentType(org.springframework.http.MediaType.APPLICATION_JSON).content("{\"lang\":\"de\"}"))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isBadRequest());
        long langEntries = auditService.search(new AuditFilter(AuditAction.ACTION_OTHER, null, null, null,
                null, null, null, null, null), 0, 50).content().stream()
                .filter(e -> patient.getId().equals(e.actorId())).count();
        assertThat(langEntries).isEqualTo(1);

        // O'z yozuvi bor amal (parol almashtirish) ikki marta yozilmaydi
        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put("/api/auth/password")
                        .header("Authorization", "Bearer " + token)
                        .contentType(org.springframework.http.MediaType.APPLICATION_JSON)
                        .content("{\"currentPassword\":\"" + PASSWORD + "\",\"newPassword\":\"Yangi2026parol\"}"))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isOk());
        assertThat(auditService.search(new AuditFilter(AuditAction.ACTION_SECURITY, null, null, null,
                null, null, null, null, null), 0, 50).content()).noneMatch(e -> patient.getId().equals(e.actorId()));
    }

    @Test
    void routesAreGroupedForTheJournalFilter() {
        assertThat(uz.klinika.audit.ApiAuditInterceptor.class).isNotNull();
        assertThat(AuditAction.ACTION_STOCK.category()).isEqualTo(AuditAction.Category.STOCK);
        assertThat(AuditAction.ACTION_OTHER.category()).isEqualTo(AuditAction.Category.OTHER);
    }

    @Test
    void forgottenPasswordIsReplacedByTemporaryOneThatMustBeChanged() {
        User admin = userRepository.save(new User(unique("a"), "x", "Admin", null, Role.ADMIN));
        User receptionist = userRepository.save(new User(unique("r"), passwordEncoder.encode(PASSWORD), "Registrator", null, Role.RECEPTIONIST));
        var oldSession = authService.login(new LoginRequest(receptionist.getEmail(), PASSWORD, true), BROWSER);

        AdminUserService.TempPassword temp = adminUserService.issueTemporaryPassword(admin.getId(), receptionist.getId());
        assertThat(temp.password()).matches("Bx-[a-z2-9]{4}-[a-z2-9]{4}");
        // Bazada parol emas, faqat xesh
        assertThat(userRepository.findById(receptionist.getId()).orElseThrow().getPasswordHash()).doesNotContain(temp.password());

        // Eski parol va eski seans ishlamaydi
        assertThatThrownBy(() -> authService.login(new LoginRequest(receptionist.getEmail(), PASSWORD, true), BROWSER))
                .isInstanceOf(BadCredentialsException.class);
        assertThatThrownBy(() -> authService.refresh(oldSession.session().token(), BROWSER))
                .isInstanceOf(BadCredentialsException.class);

        // Vaqtinchalik parol bilan kiradi va undan o'z parolini qo'yish talab qilinadi
        var login = authService.login(new LoginRequest(receptionist.getEmail(), temp.password(), true), BROWSER);
        assertThat(login.body().user().mustChangePassword()).isTrue();
        var changed = authService.changePassword(receptionist.getId(),
                new AuthDtos.ChangePasswordRequest(temp.password(), "Yangi2026parol"), BROWSER);
        assertThat(changed.body().user().mustChangePassword()).isFalse();

        var audit = auditService.search(new AuditFilter(AuditAction.TEMP_PASSWORD_ISSUED, null, null, null,
                null, null, null, null, null), 0, 10);
        assertThat(audit.content()).anyMatch(e -> receptionist.getId().equals(e.entityId()));

        // O'zi va boshqa admin uchun bu yo'l yopiq
        User otherAdmin = userRepository.save(new User(unique("a2"), "x", "Admin 2", null, Role.ADMIN));
        assertThatThrownBy(() -> adminUserService.issueTemporaryPassword(admin.getId(), admin.getId()))
                .isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> adminUserService.issueTemporaryPassword(admin.getId(), otherAdmin.getId()))
                .isInstanceOf(ForbiddenException.class);
    }

    @Test
    void demoAccountCannotChangePasswordOrTwoFactorAndDemoLoginIsOffWhenDemoDataIsOff() {
        User demo = new User(unique("demo"), passwordEncoder.encode(PASSWORD), "Demo Bemor", null, Role.PATIENT);
        demo.setDemo(true);
        User saved = userRepository.save(demo);

        assertThatThrownBy(() -> authService.changePassword(saved.getId(),
                new AuthDtos.ChangePasswordRequest(PASSWORD, "Yangi2026parol"), BROWSER)).isInstanceOf(ForbiddenException.class);
        assertThatThrownBy(() -> twoFactorService.setup(saved.getId())).isInstanceOf(ForbiddenException.class);
        assertThatThrownBy(() -> authService.logoutEverywhere(saved.getId())).isInstanceOf(ForbiddenException.class);

        // Test profilida demo ma'lumotlar o'chiq: demo kirish ham yo'q
        assertThat(authService.demoRoles()).isEmpty();
        assertThatThrownBy(() -> authService.demoLogin(Role.PATIENT, BROWSER)).isInstanceOf(NotFoundException.class);
        assertThatThrownBy(() -> authService.demoLogin(Role.ADMIN, BROWSER)).isInstanceOf(NotFoundException.class);
    }

    private static String unique(String prefix) {
        return prefix + "-" + UUID.randomUUID() + "@test.uz";
    }
}
