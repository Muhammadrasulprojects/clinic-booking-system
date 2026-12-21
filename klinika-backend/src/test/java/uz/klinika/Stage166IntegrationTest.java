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

import org.mockito.ArgumentCaptor;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import uz.klinika.auth.AuthResponse;
import uz.klinika.auth.AuthService;
import uz.klinika.auth.EmailNotVerifiedException;
import uz.klinika.auth.LoginRequest;
import uz.klinika.auth.RegisterRequest;
import uz.klinika.common.BadRequestException;
import uz.klinika.notification.MailService;
import uz.klinika.session.ClientInfo;
import uz.klinika.user.Permission;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.ArrayList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.timeout;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 16.6: haqiqiy email (ro'yxatdan o'tishda kod), kassir va omborchi rollari, bitta vaqtga parallel yozilish.
 * Bu sinfda kod tekshiruvi yoqilgan (test profilida standart o'chiq), xat yuborish esa soxta MailService orqali.
 */
@SpringBootTest(properties = {"app.auth.verify-email=true", "app.mail.enabled=true"})
@ActiveProfiles("test")
@Testcontainers
class Stage166IntegrationTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    @MockitoBean MailService mailService;

    @Autowired UserRepository userRepository;
    @Autowired DoctorRepository doctorRepository;
    @Autowired SpecialtyRepository specialtyRepository;
    @Autowired WorkingHoursRepository workingHoursRepository;
    @Autowired AppointmentService appointmentService;
    @Autowired AuthService authService;

    @AfterEach
    void signOut() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void registrationNeedsTheCodeFromTheEmail() {
        String email = unique("bemor");
        // 16.10: kod yuborilgani (true) bo'lsagina kod so'raladi; yuborilmasa akkaunt darhol ochiladi (Stage169)
        when(mailService.sendVerificationCode(anyString(), anyString(), anyString(), anyString())).thenReturn(true);
        AuthResponse res = authService.register(new RegisterRequest(email, "Yaxshi-Parol-2026", "Ali Valiyev", TestPhones.next(), "uz"),
                ClientInfo.unknown()).body();
        assertThat(res.token()).isNull();
        assertThat(res.verifyEmail()).isEqualTo(email);

        ArgumentCaptor<String> code = ArgumentCaptor.forClass(String.class);
        verify(mailService, timeout(2000)).sendVerificationCode(eq(email), anyString(), anyString(), code.capture());

        // Kod kiritilmaguncha kirib bo'lmaydi
        assertThatThrownBy(() -> authService.login(new LoginRequest(email, "Yaxshi-Parol-2026", false), ClientInfo.unknown()))
                .isInstanceOf(EmailNotVerifiedException.class);
        // Noto'g'ri kod rad etiladi va urinish hisoblanadi
        String wrong = code.getValue().equals("000000") ? "111111" : "000000";
        assertThatThrownBy(() -> authService.verifyEmail(email, wrong, ClientInfo.unknown()))
                .isInstanceOf(BadRequestException.class).hasMessageContaining("4");
        // To'g'ri kod: darhol tizimga kiradi
        AuthResponse ok = authService.verifyEmail(email, code.getValue(), ClientInfo.unknown()).body();
        assertThat(ok.token()).isNotBlank();
        assertThat(userRepository.findByEmail(email).orElseThrow().isEmailVerified()).isTrue();
        // Endi shu email bilan qayta ro'yxatdan o'tib bo'lmaydi
        assertThatThrownBy(() -> authService.register(new RegisterRequest(email, "Boshqa-Parol-2026", "X", null, "uz"),
                ClientInfo.unknown())).hasMessageContaining("mavjud");
    }

    @Test
    void cashierAndWarehouseGetOnlyTheirOwnPermissionsByDefault() {
        assertThat(Permission.defaults(Role.CASHIER)).containsExactlyInAnyOrder(Permission.CASH, Permission.REFUNDS);
        assertThat(Permission.defaults(Role.WAREHOUSE)).containsExactly(Permission.STOCK);
        assertThat(Permission.effective(Role.CASHIER, "CASH,STOCK,CRM")).containsExactly(Permission.CASH);
        assertThat(user(Role.CASHIER, false).getId()).isNotNull(); // bazadagi CHECK cheklovi yangi rolni qabul qiladi
        assertThat(user(Role.WAREHOUSE, false).getId()).isNotNull();
    }

    /** 8 ta registrator bir vaqtda bitta bo'sh vaqtga turli bemorlarni yozadi: faqat bittasi o'tadi. */
    @Test
    void parallelBookingsOfTheSameSlotLetOnlyOneThrough() throws Exception {
        Doctor doctor = doctor(false);
        User staff = user(Role.RECEPTIONIST, false);
        var slot = LocalDate.now().plusDays(3).atTime(11, 0);
        int n = 8;
        List<User> patients = new ArrayList<>();
        for (int i = 0; i < n; i++) patients.add(user(Role.PATIENT, false));

        ExecutorService pool = Executors.newFixedThreadPool(n);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<Boolean>> results = new ArrayList<>();
        for (User p : patients) {
            Callable<Boolean> task = () -> {
                start.await();
                try {
                    appointmentService.bookByStaff(staff.getId(), p.getId(), null, doctor.getId(), null, slot);
                    return true;
                } catch (RuntimeException e) {
                    return false;
                }
            };
            results.add(pool.submit(task));
        }
        start.countDown();
        int ok = 0;
        for (Future<Boolean> f : results) if (f.get()) ok++;
        pool.shutdown();
        assertThat(ok).isEqualTo(1);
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
