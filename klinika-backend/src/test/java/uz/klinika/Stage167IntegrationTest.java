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

import java.util.ArrayList;
import uz.klinika.appointment.AppointmentRepository;
import uz.klinika.appointment.AppointmentStatus;
import uz.klinika.telegram.BotReply;
import uz.klinika.telegram.BotRouter;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 16.7: Telegram bot menyulari. Telegram'ning o'zi kerak emas: BotRouter javoblari (matn va tugmalar) tekshiriladi.
 * Bemor bot orqali to'liq yoziladi (mutaxassislik → shifokor → kun → vaqt) va bekor qiladi; ulanmagan chat
 * faqat ochiq ma'lumotni ko'radi; shifokor o'z jadvalini ko'radi.
 */
@SpringBootTest
@ActiveProfiles("test")
@Testcontainers
class Stage167IntegrationTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    @Autowired UserRepository userRepository;
    @Autowired DoctorRepository doctorRepository;
    @Autowired SpecialtyRepository specialtyRepository;
    @Autowired WorkingHoursRepository workingHoursRepository;
    @Autowired AppointmentRepository appointmentRepository;
    @Autowired BotRouter router;

    @AfterEach
    void signOut() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void patientBooksAndCancelsThroughTheBot() {
        Doctor doctor = doctor(false);
        User patient = user(Role.PATIENT, false);
        long chat = linkChat(patient);

        BotReply menu = router.onText(chat, "/menu", "uz");
        assertThat(buttons(menu)).contains("b", "a", "q", "r", "i", "l");

        // 1) mutaxassislik → 2) shifokor → 3) kun → 4) vaqt → tasdiqlash
        assertThat(buttons(router.onCallback(chat, "b", "uz"))).contains("bs:" + doctor.getSpecialty().getId());
        assertThat(buttons(router.onCallback(chat, "bs:" + doctor.getSpecialty().getId(), "uz"))).contains("bd:" + doctor.getId());
        String day = buttons(router.onCallback(chat, "bd:" + doctor.getId(), "uz")).stream()
                .filter(d -> d.startsWith("bt:")).findFirst().orElseThrow();
        String slot = buttons(router.onCallback(chat, day, "uz")).stream()
                .filter(d -> d.startsWith("bk:")).findFirst().orElseThrow();
        String confirm = buttons(router.onCallback(chat, slot, "uz")).stream()
                .filter(d -> d.startsWith("by:")).findFirst().orElseThrow();
        BotReply booked = router.onCallback(chat, confirm, "uz");
        assertThat(booked.text()).contains("Yozildingiz");

        var appointment = appointmentRepository.findTop100ByPatientIdOrderByStartAtDesc(patient.getId()).get(0);
        assertThat(appointment.getStatus().isActive()).isTrue();
        // Shu vaqtni ikkinchi marta olib bo'lmaydi: saytdagi qoida botda ham ishlaydi
        assertThat(router.onCallback(chat, confirm, "uz").text()).startsWith("⚠️");

        // Qabullarim → bekor qilish
        assertThat(buttons(router.onCallback(chat, "a", "uz"))).contains("ac:" + appointment.getId());
        router.onCallback(chat, "acy:" + appointment.getId(), "uz");
        assertThat(appointmentRepository.findById(appointment.getId()).orElseThrow().getStatus()).isEqualTo(AppointmentStatus.CANCELLED);
    }

    @Test
    void strangerSeesOnlyPublicInfoAndCannotTouchOthersVisits() {
        BotReply guest = router.onText(424242L, "/qabullar", "ru");
        assertThat(guest.text()).contains("BaxaMed");
        assertThat(buttons(guest)).containsExactly("i");

        // Boshqa bemorning qabulini bekor qilib bo'lmaydi
        Doctor doctor = doctor(false);
        User owner = user(Role.PATIENT, false);
        User other = user(Role.PATIENT, false);
        long chat = linkChat(other);
        var a = new uz.klinika.appointment.Appointment();
        a.setPatient(owner);
        a.setDoctor(doctor);
        a.setStartAt(java.time.LocalDate.now().plusDays(2).atTime(10, 0));
        a.setEndAt(a.getStartAt().plusMinutes(30));
        a.setStatus(AppointmentStatus.PENDING);
        a = appointmentRepository.save(a);
        assertThat(router.onCallback(chat, "acy:" + a.getId(), "uz").text()).startsWith("⚠️");
        assertThat(appointmentRepository.findById(a.getId()).orElseThrow().getStatus()).isEqualTo(AppointmentStatus.PENDING);
    }

    @Test
    void doctorSeesTodayAndAdminSeesTheClinicPulse() {
        Doctor doctor = doctor(false);
        long chat = linkChat(doctor.getUser());
        assertThat(buttons(router.onText(chat, "/menu", "uz"))).contains("dt", "dn");
        assertThat(router.onCallback(chat, "dt", "uz").text()).contains("qabul");

        User admin = user(Role.ADMIN, false);
        long adminChat = linkChat(admin);
        BotReply pulse = router.onCallback(adminChat, "st", "uz");
        assertThat(pulse.text()).contains("Qabullar", "Tushum", "Ochiq xatolar");
    }

    @Test
    void menusFollowRolesAndPermissions() {
        // Bemor: dorilar va to'lovlar (16.12)
        User patient = user(Role.PATIENT, false);
        long pc = linkChat(patient);
        assertThat(buttons(router.onText(pc, "/menu", "uz"))).contains("md", "pay");
        assertThat(router.onText(pc, "/dorilar", "uz").text()).contains("Bugungi dorilar");
        assertThat(router.onText(pc, "/tolovlar", "uz").text()).contains("Qarz yo'q");
        // Bemor xodim bo'limini ocholmaydi
        assertThat(router.onCallback(pc, "cs", "uz").text()).doesNotContain("Kassa");

        // Registrator: standart ruxsatlar bilan ertangi qabullar va qo'ng'iroqlar bor
        User rec = user(Role.RECEPTIONIST, false);
        long rc = linkChat(rec);
        assertThat(buttons(router.onText(rc, "/menu", "uz"))).contains("st", "tm", "cr", "cs", "sk");
        assertThat(router.onCallback(rc, "tm", "uz").text()).contains("qabul");
        assertThat(router.onCallback(rc, "cr", "uz").text()).contains("qo'ng'iroq");

        // Admin ombor va CRM ruxsatini olib qo'ydi: tugmalar ham, buyruqlar ham yo'q
        rec.setPermissions("APPOINTMENTS,CASH");
        userRepository.save(rec);
        List<String> after = buttons(router.onText(rc, "/menu", "uz"));
        assertThat(after).contains("tm", "cs").doesNotContain("sk", "cr");
        assertThat(router.onCallback(rc, "sk", "uz").text()).doesNotContain("Ombor holati");
        assertThat(router.onCallback(rc, "cr", "uz").text()).doesNotContain("qo'ng'iroq qilish kerak");

        // Omborchidan ombor olinsa, menyuda ombor yo'q
        User wh = user(Role.WAREHOUSE, false);
        wh.setPermissions("");
        userRepository.save(wh);
        long wc = linkChat(wh);
        assertThat(buttons(router.onText(wc, "/menu", "uz"))).doesNotContain("sk");

        // Admin: hafta va tizim
        User admin = user(Role.ADMIN, false);
        long ac = linkChat(admin);
        assertThat(buttons(router.onText(ac, "/menu", "uz"))).contains("wk", "sy", "tm", "cr", "lq");
        assertThat(router.onCallback(ac, "wk", "uz").text()).contains("Oxirgi 7 kun", "Saytga kirganlar");
        assertThat(router.onCallback(ac, "sy", "uz").text()).contains("Tizim holati", "Ochiq xatolar");
    }

    private long linkChat(User u) {
        long chat = 900_000L + u.getId();
        u.setTelegramChatId(chat);
        userRepository.save(u);
        return chat;
    }

    private static List<String> buttons(BotReply reply) {
        return reply.keyboard().stream().flatMap(List::stream).map(BotReply.Button::data).filter(java.util.Objects::nonNull).toList();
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
