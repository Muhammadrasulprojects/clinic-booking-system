package uz.klinika;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import uz.klinika.appointment.AppointmentService;
import uz.klinika.appointment.BookAppointmentRequest;
import uz.klinika.billing.BillingService;
import uz.klinika.billing.CashReport;
import uz.klinika.billing.CreateInvoiceRequest;
import uz.klinika.billing.InvoiceResponse;
import uz.klinika.billing.InvoiceStatus;
import uz.klinika.billing.PayRequest;
import uz.klinika.billing.PaymentMethod;
import uz.klinika.billing.ShiftRequests;
import uz.klinika.billing.ShiftService;
import uz.klinika.common.BadRequestException;
import uz.klinika.common.ConflictException;
import uz.klinika.doctor.Doctor;
import uz.klinika.doctor.DoctorRepository;
import uz.klinika.followup.FollowUpRequest;
import uz.klinika.followup.FollowUpService;
import uz.klinika.orders.OrderKind;
import uz.klinika.orders.OrderRequest;
import uz.klinika.orders.OrderResponse;
import uz.klinika.orders.OrderService;
import uz.klinika.orders.OrderStatus;
import uz.klinika.payroll.PayrollReport;
import uz.klinika.payroll.PayrollService;
import uz.klinika.report.ReportService;
import uz.klinika.report.ReportSummary;
import uz.klinika.schedule.WorkingHours;
import uz.klinika.schedule.WorkingHoursRepository;
import uz.klinika.specialty.SpecialtyRepository;
import uz.klinika.user.Role;
import uz.klinika.user.User;
import uz.klinika.user.UserRepository;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** 4-bosqich: kassa, ish haqi, tahlil buyurtmasi, qayta qabul va hisobotlar. Docker kerak: mvn test */
@SpringBootTest
@ActiveProfiles("test")
@Testcontainers
class BillingAndOrdersIntegrationTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    @Autowired AppointmentService appointmentService;
    @Autowired BillingService billingService;
    @Autowired ShiftService shiftService;
    @Autowired PayrollService payrollService;
    @Autowired OrderService orderService;
    @Autowired FollowUpService followUpService;
    @Autowired ReportService reportService;
    @Autowired DoctorRepository doctorRepository;
    @Autowired UserRepository userRepository;
    @Autowired SpecialtyRepository specialtyRepository;
    @Autowired WorkingHoursRepository workingHoursRepository;
    @Autowired Clock clock;

    Doctor doctor;
    User doctorUser;
    User staff;
    LocalDateTime tomorrowAt10;

    @BeforeEach
    void setUp() {
        doctorUser = userRepository.save(new User(unique("doc"), "x", "Test Doctor", null, Role.DOCTOR));
        doctor = new Doctor();
        doctor.setUser(doctorUser);
        doctor.setSpecialty(specialtyRepository.findAll().get(0));
        doctor.setSlotMinutes(30);
        doctor = doctorRepository.save(doctor);
        for (DayOfWeek day : DayOfWeek.values()) {
            workingHoursRepository.save(new WorkingHours(doctor, day, LocalTime.of(9, 0), LocalTime.of(18, 0)));
        }
        staff = userRepository.save(new User(unique("staff"), "x", "Kassir", null, Role.RECEPTIONIST));
        shiftService.open(staff.getId(), new ShiftRequests.Open(BigDecimal.ZERO)); // to'lov uchun ochiq smena shart
        tomorrowAt10 = LocalDate.now(clock).plusDays(1).atTime(10, 0);
    }

    @Test
    void invoiceWithPartialPaymentsDiscountAndCashReport() {
        Long appointmentId = book(tomorrowAt10);
        BigDecimal cashBefore = billingService.cash(LocalDate.now(clock)).total();

        InvoiceResponse invoice = billingService.create(staff.getId(),
                new CreateInvoiceRequest(appointmentId, new BigDecimal("100000"), new BigDecimal("10000")));
        assertThat(invoice.payable()).isEqualByComparingTo("90000");
        assertThat(invoice.status()).isEqualTo(InvoiceStatus.UNPAID);

        // Bir qabulga ikkinchi hisob ochilmaydi
        assertThatThrownBy(() -> billingService.create(staff.getId(),
                new CreateInvoiceRequest(appointmentId, new BigDecimal("1"), null)))
                .isInstanceOf(ConflictException.class);

        InvoiceResponse partial = billingService.pay(staff.getId(), invoice.id(),
                new PayRequest(new BigDecimal("50000"), PaymentMethod.CASH));
        assertThat(partial.status()).isEqualTo(InvoiceStatus.PARTIAL);
        assertThat(partial.debt()).isEqualByComparingTo("40000");

        // Qoldiqdan ko'p to'lab bo'lmaydi
        assertThatThrownBy(() -> billingService.pay(staff.getId(), invoice.id(),
                new PayRequest(new BigDecimal("50000"), PaymentMethod.CARD)))
                .isInstanceOf(BadRequestException.class);
        // To'lov olingan hisobni bekor qilib bo'lmaydi
        assertThatThrownBy(() -> billingService.cancel(invoice.id())).isInstanceOf(BadRequestException.class);

        InvoiceResponse paid = billingService.pay(staff.getId(), invoice.id(),
                new PayRequest(new BigDecimal("40000"), PaymentMethod.CARD));
        assertThat(paid.status()).isEqualTo(InvoiceStatus.PAID);
        assertThat(paid.payments()).hasSize(2);

        // 16.11: bemor o'z hisobini to'lovlar tarixi bilan ochadi; boshqa bemor ocholmaydi
        InvoiceResponse mineOne = billingService.getForPatient(paid.patientId(), invoice.id());
        assertThat(mineOne.payments()).hasSize(2);
        assertThatThrownBy(() -> billingService.getForPatient(paid.patientId() + 100000, invoice.id()))
                .isInstanceOf(uz.klinika.common.NotFoundException.class);

        CashReport cash = billingService.cash(LocalDate.now(clock));
        assertThat(cash.total().subtract(cashBefore)).isEqualByComparingTo("90000");
        assertThat(cash.byMethod().get(PaymentMethod.CARD)).isGreaterThanOrEqualTo(new BigDecimal("40000"));
    }

    @Test
    void cancelledInvoiceWithoutPaymentsCanBeReopened() {
        Long appointmentId = book(tomorrowAt10.plusHours(1));
        InvoiceResponse first = billingService.create(staff.getId(),
                new CreateInvoiceRequest(appointmentId, new BigDecimal("70000"), null));
        assertThat(billingService.cancel(first.id()).status()).isEqualTo(InvoiceStatus.CANCELLED);

        InvoiceResponse second = billingService.create(staff.getId(),
                new CreateInvoiceRequest(appointmentId, new BigDecimal("80000"), null));
        assertThat(second.status()).isEqualTo(InvoiceStatus.UNPAID);
        assertThat(second.amount()).isEqualByComparingTo("80000");
    }

    @Test
    void payrollIsCommissionShareOfReceivedPayments() {
        Long appointmentId = book(tomorrowAt10.plusHours(2));
        InvoiceResponse invoice = billingService.create(staff.getId(),
                new CreateInvoiceRequest(appointmentId, new BigDecimal("200000"), null));
        billingService.pay(staff.getId(), invoice.id(), new PayRequest(new BigDecimal("200000"), PaymentMethod.CASH));

        payrollService.setCommission(doctor.getId(), new BigDecimal("30"));
        PayrollReport report = payrollService.report(null, null);
        PayrollReport.Row row = report.rows().stream()
                .filter(r -> r.doctorId().equals(doctor.getId())).findFirst().orElseThrow();
        assertThat(row.revenue()).isEqualByComparingTo("200000");
        assertThat(row.salary()).isEqualByComparingTo("60000");

        var earnings = payrollService.earnings(doctorUser.getId(), null, null);
        assertThat(earnings.salary()).isEqualByComparingTo("60000");
        assertThat(earnings.daily()).hasSize(1);
    }

    @Test
    void labOrderFlowFromDoctorToLaborantToPatient() {
        Long appointmentId = book(tomorrowAt10.plusHours(3));
        Long patientId = lastPatientId;
        User laborant = userRepository.save(new User(unique("lab"), "x", "Laborant", null, Role.LABORANT));

        OrderResponse order = orderService.create(doctorUser.getId(), appointmentId,
                new OrderRequest(OrderKind.LAB, "Umumiy qon tahlili", "Och qoringa", null));
        assertThat(order.status()).isEqualTo(OrderStatus.ORDERED);
        assertThat(orderService.labQueue()).anyMatch(o -> o.id().equals(order.id()));

        // Yo'llanmada mutaxassislik majburiy
        assertThatThrownBy(() -> orderService.create(doctorUser.getId(), appointmentId,
                new OrderRequest(OrderKind.REFERRAL, "Ko'rik", null, null)))
                .isInstanceOf(BadRequestException.class);

        // Fayl PDF emas: rad etiladi, buyurtma ochiq qoladi
        assertThatThrownBy(() -> orderService.uploadResult(laborant.getId(), order.id(), "Qon",
                new MockMultipartFile("file", "a.pdf", "application/pdf", "not a pdf".getBytes()), true))
                .isInstanceOf(BadRequestException.class);

        byte[] pdf = "%PDF-1.4 test".getBytes();
        OrderResponse done = orderService.uploadResult(laborant.getId(), order.id(), "Qon tahlili",
                new MockMultipartFile("file", "qon.pdf", "application/pdf", pdf), true);
        assertThat(done.status()).isEqualTo(OrderStatus.DONE);
        assertThat(orderService.labQueue()).noneMatch(o -> o.id().equals(order.id()));
        assertThat(orderService.mine(patientId)).anyMatch(o -> o.id().equals(order.id()));

        // 16.12: bajarilgan buyurtmaga 24 soat ichida yana fayl qo'shiladi (holat o'zgarmaydi, bemorga qayta xabar yo'q);
        // shifokor esa bajarilgan buyurtmani bekor qila olmaydi
        OrderResponse again = orderService.uploadResult(laborant.getId(), order.id(), "Yana",
                new MockMultipartFile("file", "qon2.pdf", "application/pdf", pdf), true);
        assertThat(again.status()).isEqualTo(OrderStatus.DONE);
        assertThatThrownBy(() -> orderService.cancel(doctorUser.getId(), order.id()))
                .isInstanceOf(BadRequestException.class);
    }

    @Test
    void laborantCancelsOrderWithReasonAndPatientSeesIt() {
        Long appointmentId = book(tomorrowAt10.plusHours(4));
        Long patientId = lastPatientId;
        User laborant = userRepository.save(new User(unique("lab"), "x", "Laborant", null, Role.LABORANT));
        OrderResponse order = orderService.create(doctorUser.getId(), appointmentId,
                new OrderRequest(OrderKind.LAB, "Biokimyo", null, null));

        // Sabab majburiy
        assertThatThrownBy(() -> orderService.labCancel(laborant.getId(), order.id(), " "))
                .isInstanceOf(BadRequestException.class);

        OrderResponse cancelled = orderService.labCancel(laborant.getId(), order.id(), "Namuna yaroqsiz");
        assertThat(cancelled.status()).isEqualTo(OrderStatus.CANCELLED);
        assertThat(cancelled.cancelReason()).isEqualTo("Namuna yaroqsiz");
        assertThat(cancelled.cancelledAt()).isNotNull();
        assertThat(orderService.labQueue()).noneMatch(o -> o.id().equals(order.id()));
        assertThat(orderService.labCancelled()).anyMatch(o -> o.id().equals(order.id()));
        assertThat(orderService.mine(patientId)).anyMatch(o -> o.id().equals(order.id()) && o.cancelReason() != null);
        assertThat(orderService.forAppointment(doctorUser.getId(), appointmentId))
                .anyMatch(o -> o.id().equals(order.id()) && "Namuna yaroqsiz".equals(o.cancelReason()));

        // Ikkinchi marta bekor qilib ham, natija yuklab ham bo'lmaydi
        assertThatThrownBy(() -> orderService.labCancel(laborant.getId(), order.id(), "Yana"))
                .isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> orderService.uploadResult(laborant.getId(), order.id(), "Qon",
                new MockMultipartFile("file", "qon.pdf", "application/pdf", "%PDF-1.4 x".getBytes()), true))
                .isInstanceOf(BadRequestException.class);
    }

    @Test
    void followUpReminderIsSentOnceAndSkippedAfterBooking() {
        Long appointmentId = book(tomorrowAt10.plusHours(4));
        assertThatThrownBy(() -> followUpService.set(doctorUser.getId(), appointmentId,
                new FollowUpRequest(LocalDate.now(clock).minusDays(1), null)))
                .isInstanceOf(BadRequestException.class);

        // Sana 2 kundan keyin: eslatish oynasiga tushadi
        followUpService.set(doctorUser.getId(), appointmentId,
                new FollowUpRequest(LocalDate.now(clock).plusDays(2), "Qon bosimini o'lchang"));
        assertThat(followUpService.forDoctor(doctorUser.getId())).hasSize(1);
        assertThat(followUpService.sendDueReminders()).isGreaterThanOrEqualTo(1);
        assertThat(followUpService.sendDueReminders()).isZero(); // ikkinchi marta yuborilmaydi
    }

    @Test
    void reportsRunWithoutErrors() {
        Long appointmentId = book(tomorrowAt10.plusHours(5));
        billingService.create(staff.getId(), new CreateInvoiceRequest(appointmentId, new BigDecimal("50000"), null));

        ReportSummary s = reportService.summary(LocalDate.now(clock).minusDays(6), LocalDate.now(clock));
        assertThat(s.daily()).hasSize(7);
        assertThat(s.revenueByMethod()).containsKeys("CASH", "CARD", "TRANSFER");
        assertThat(s.outstandingDebt()).isGreaterThanOrEqualTo(new BigDecimal("50000"));
        assertThat(s.doctors()).isNotEmpty();
        assertThat(s.patients().active()).isGreaterThanOrEqualTo(0);

        assertThatThrownBy(() -> reportService.summary(LocalDate.now(clock), LocalDate.now(clock).minusDays(1)))
                .isInstanceOf(BadRequestException.class);
    }

    // ---------------- yordamchi ----------------

    Long lastAppointmentId;
    Long lastPatientId;

    private Long book(LocalDateTime at) {
        lastPatientId = userRepository.save(new User(unique("patient"), "x", "Test Patient", null, Role.PATIENT)).getId();
        lastAppointmentId = appointmentService.book(lastPatientId,
                new BookAppointmentRequest(doctor.getId(), null, null, at)).id();
        return lastAppointmentId;
    }

    private static String unique(String prefix) {
        return prefix + "-" + UUID.randomUUID() + "@test.uz";
    }
}
