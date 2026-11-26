package uz.klinika;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.test.context.ActiveProfiles;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import uz.klinika.appointment.Appointment;
import uz.klinika.appointment.AppointmentRepository;
import uz.klinika.appointment.AppointmentStatus;
import uz.klinika.billing.BillingService;
import uz.klinika.billing.CreateInvoiceRequest;
import uz.klinika.billing.InvoiceResponse;
import uz.klinika.billing.PayRequest;
import uz.klinika.billing.PaymentMethod;
import uz.klinika.billing.ShiftRequests;
import uz.klinika.billing.ShiftService;
import uz.klinika.doctor.Doctor;
import uz.klinika.doctor.DoctorRepository;
import uz.klinika.report.ManagementReport;
import uz.klinika.report.ManagementReportService;
import uz.klinika.specialty.SpecialtyRepository;
import uz.klinika.user.Role;
import uz.klinika.user.User;
import uz.klinika.user.UserRepository;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/** 7-bosqich: rahbar hisoboti haqiqiy bazada to'g'ri hisoblanadi. Docker kerak. */
@SpringBootTest
@ActiveProfiles("test")
@Testcontainers
class Stage7IntegrationTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    @Autowired ManagementReportService reportService;
    @Autowired AppointmentRepository appointmentRepository;
    @Autowired BillingService billingService;
    @Autowired ShiftService shiftService;
    @Autowired DoctorRepository doctorRepository;
    @Autowired UserRepository userRepository;
    @Autowired SpecialtyRepository specialtyRepository;
    @Autowired Clock clock;

    Doctor doctor;
    User staff;

    @BeforeEach
    void setUp() {
        User doctorUser = userRepository.save(new User(unique("doc"), "x", "Report Doctor", null, Role.DOCTOR));
        doctor = new Doctor();
        doctor.setUser(doctorUser);
        doctor.setSpecialty(specialtyRepository.findAll().get(0));
        doctor.setSlotMinutes(30);
        doctor = doctorRepository.save(doctor);
        staff = userRepository.save(new User(unique("staff"), "x", "Kassir", null, Role.RECEPTIONIST));
    }

    @Test
    void managementReportCountsVisitsCashReturningAndComparesWithPreviousPeriod() {
        LocalDate today = LocalDate.now(clock);
        User returning = patient();
        User fresh = patient();
        // Oldingi davrda bitta qabul (qaytib kelgan bemor shu orqali aniqlanadi)
        completed(returning, today.minusDays(40).atTime(10, 0));
        shiftService.open(staff.getId(), new ShiftRequests.Open(BigDecimal.ZERO));
        Long a1 = completed(returning, today.minusDays(3).atTime(10, 0));
        Long a2 = completed(fresh, today.minusDays(2).atTime(11, 0));
        Appointment noShow = new Appointment(fresh, doctor, today.minusDays(1).atTime(12, 0), today.minusDays(1).atTime(12, 30));
        noShow.setStatus(AppointmentStatus.NO_SHOW);
        appointmentRepository.save(noShow);
        pay(a1, "100000");
        pay(a2, "50000");

        ManagementReport r = reportService.build(today.minusDays(6), today);

        assertThat(kpi(r, "visits").value()).isEqualByComparingTo("2");
        assertThat(kpi(r, "cashIn").value()).isEqualByComparingTo("150000");
        assertThat(kpi(r, "newPatients").value()).isEqualByComparingTo("1");
        assertThat(kpi(r, "returning").value()).isEqualByComparingTo("50.0");
        assertThat(kpi(r, "noShow").value()).isEqualByComparingTo("33.3");
        assertThat(r.prevTo()).isEqualTo(today.minusDays(7));
        assertThat(r.months()).hasSize(12);
        assertThat(r.doctors()).anyMatch(d -> d.doctorId().equals(doctor.getId())
                && d.completed() == 2 && d.revenue().compareTo(new BigDecimal("150000")) == 0);
        assertThat(r.money().byMethod().get("CASH")).isEqualByComparingTo("150000");
        assertThat(r.heatmap()).isNotEmpty();
        assertThat(r.insights()).isNotEmpty();
    }

    private ManagementReport.Kpi kpi(ManagementReport r, String key) {
        return r.kpis().stream().filter(k -> k.key().equals(key)).findFirst().orElseThrow();
    }

    private void pay(Long appointmentId, String amount) {
        InvoiceResponse inv = billingService.create(staff.getId(), new CreateInvoiceRequest(appointmentId, new BigDecimal(amount), null));
        billingService.pay(staff.getId(), inv.id(), new PayRequest(inv.payable(), PaymentMethod.CASH));
    }

    private Long completed(User patient, LocalDateTime start) {
        Appointment a = new Appointment(patient, doctor, start, start.plusMinutes(30));
        a.setStatus(AppointmentStatus.COMPLETED);
        return appointmentRepository.save(a).getId();
    }

    private User patient() {
        return userRepository.save(new User(unique("p"), "x", "Bemor", null, Role.PATIENT));
    }

    private static String unique(String prefix) {
        return prefix + "-" + UUID.randomUUID() + "@test.uz";
    }
}
