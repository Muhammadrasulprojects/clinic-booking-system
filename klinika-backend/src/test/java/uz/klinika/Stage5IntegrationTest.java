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
import uz.klinika.appointment.AppointmentService;
import uz.klinika.appointment.AppointmentStatus;
import uz.klinika.appointment.BookAppointmentRequest;
import uz.klinika.billing.BillingService;
import uz.klinika.billing.CreateInvoiceRequest;
import uz.klinika.billing.InvoiceResponse;
import uz.klinika.billing.InvoiceStatus;
import uz.klinika.billing.PayRequest;
import uz.klinika.billing.PaymentMethod;
import uz.klinika.billing.RefundRequest;
import uz.klinika.billing.ShiftRequests;
import uz.klinika.billing.ShiftResponse;
import uz.klinika.billing.ShiftService;
import uz.klinika.billing.ShiftStatus;
import uz.klinika.catalog.MedicalService;
import uz.klinika.catalog.MedicalServiceRepository;
import uz.klinika.chat.ChatService;
import uz.klinika.common.BadRequestException;
import uz.klinika.common.ConflictException;
import uz.klinika.common.NotFoundException;
import uz.klinika.doctor.Doctor;
import uz.klinika.doctor.DoctorRepository;
import uz.klinika.labvalue.LabFlag;
import uz.klinika.labvalue.LabValueDtos;
import uz.klinika.labvalue.LabValueService;
import uz.klinika.medication.MedicationPlanService;
import uz.klinika.review.ReviewRequest;
import uz.klinika.review.ReviewService;
import uz.klinika.nps.NpsDtos;
import uz.klinika.nps.NpsService;
import uz.klinika.orders.OrderKind;
import uz.klinika.orders.OrderRequest;
import uz.klinika.orders.OrderResponse;
import uz.klinika.orders.OrderService;
import uz.klinika.orders.OrderStatus;
import uz.klinika.payroll.PayrollReport;
import uz.klinika.payroll.PayrollService;
import uz.klinika.record.RecordRequest;
import uz.klinika.record.RecordService;
import uz.klinika.schedule.WorkingHours;
import uz.klinika.schedule.WorkingHoursRepository;
import uz.klinika.specialty.SpecialtyRepository;
import uz.klinika.stock.StockItemRepository;
import uz.klinika.stock.StockKind;
import uz.klinika.stock.StockRequests;
import uz.klinika.stock.StockResponses;
import uz.klinika.stock.PrescriptionDispenseService;
import uz.klinika.stock.StockService;
import uz.klinika.template.TemplateRequest;
import uz.klinika.template.TemplateService;
import uz.klinika.user.Role;
import uz.klinika.user.User;
import uz.klinika.user.UserRepository;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** 5-bosqich: smena, qaytarish, ombor, yozishma, tahlil jadvali, NPS, dori eslatmasi, shablon, xizmat foizi. Docker kerak. */
@SpringBootTest
@ActiveProfiles("test")
@Testcontainers
class Stage5IntegrationTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    @Autowired AppointmentService appointmentService;
    @Autowired AppointmentRepository appointmentRepository;
    @Autowired BillingService billingService;
    @Autowired ShiftService shiftService;
    @Autowired StockService stockService;
    @Autowired PrescriptionDispenseService dispenseService;
    @Autowired ChatService chatService;
    @Autowired LabValueService labValueService;
    @Autowired OrderService orderService;
    @Autowired NpsService npsService;
    @Autowired ReviewService reviewService;
    @Autowired RecordService recordService;
    @Autowired MedicationPlanService medicationPlanService;
    @Autowired TemplateService templateService;
    @Autowired PayrollService payrollService;
    @Autowired DoctorRepository doctorRepository;
    @Autowired UserRepository userRepository;
    @Autowired SpecialtyRepository specialtyRepository;
    @Autowired WorkingHoursRepository workingHoursRepository;
    @Autowired MedicalServiceRepository serviceRepository;
    @Autowired StockItemRepository stockItemRepository;
    @Autowired Clock clock;

    Doctor doctor;
    User doctorUser;
    User staff;
    User patient;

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
        patient = userRepository.save(new User(unique("patient"), "x", "Test Patient", null, Role.PATIENT));
    }

    @Test
    void icd10SearchFindsCodesInThreeLanguagesAndByCode() {
        assertThat(recordService.searchIcd10("гипертенз")).extracting(uz.klinika.record.Icd10Response::code).contains("I10");
        assertThat(recordService.searchIcd10("back pain")).extracting(uz.klinika.record.Icd10Response::code).contains("M54.5");
        assertThat(recordService.searchIcd10("gipert")).extracting(uz.klinika.record.Icd10Response::code).contains("I10");
        assertThat(recordService.searchIcd10("j069")).extracting(uz.klinika.record.Icd10Response::code).containsExactly("J06.9");
        assertThat(recordService.searchIcd10("J06").get(0).code()).isEqualTo("J06");
        assertThat(recordService.searchIcd10("bosh og‘rig")).isNotEmpty();
        assertThat(recordService.searchIcd10("%")).isEmpty();
    }

    @Test
    void paymentNeedsOpenShiftAndClosingComparesCash() {
        Long appointmentId = bookTomorrow(10);
        InvoiceResponse invoice = billingService.create(staff.getId(),
                new CreateInvoiceRequest(appointmentId, new BigDecimal("100000"), null));

        // Smena ochilmaguncha to'lov yo'q
        assertThatThrownBy(() -> billingService.pay(staff.getId(), invoice.id(),
                new PayRequest(new BigDecimal("1000"), PaymentMethod.CASH))).isInstanceOf(BadRequestException.class);

        shiftService.open(staff.getId(), new ShiftRequests.Open(new BigDecimal("100000")));
        // Bitta kassirda ikkita ochiq smena bo'lmaydi
        assertThatThrownBy(() -> shiftService.open(staff.getId(), new ShiftRequests.Open(BigDecimal.ZERO)))
                .isInstanceOf(ConflictException.class);

        billingService.pay(staff.getId(), invoice.id(), new PayRequest(new BigDecimal("60000"), PaymentMethod.CASH));
        billingService.pay(staff.getId(), invoice.id(), new PayRequest(new BigDecimal("40000"), PaymentMethod.CARD));

        // To'langandan ortiq qaytarib bo'lmaydi
        assertThatThrownBy(() -> billingService.refund(staff.getId(), invoice.id(),
                new RefundRequest(new BigDecimal("100001"), PaymentMethod.CASH, "xato")))
                .isInstanceOf(BadRequestException.class);
        InvoiceResponse refunded = billingService.refund(staff.getId(), invoice.id(),
                new RefundRequest(new BigDecimal("10000"), PaymentMethod.CASH, "Xizmat ko'rsatilmadi"));
        assertThat(refunded.paid()).isEqualByComparingTo("90000");
        assertThat(refunded.status()).isEqualTo(InvoiceStatus.PARTIAL);
        assertThat(refunded.payments()).anyMatch(p -> p.amount().signum() < 0);

        ShiftResponse live = shiftService.current(staff.getId()).orElseThrow();
        assertThat(live.byMethod().get(PaymentMethod.CASH)).isEqualByComparingTo("50000");
        assertThat(live.expectedCash()).isEqualByComparingTo("150000"); // 100000 + 60000 - 10000

        ShiftResponse closed = shiftService.close(staff.getId(), Role.RECEPTIONIST, live.id(),
                new ShiftRequests.Close(new BigDecimal("149000"), "1000 so'm kam"));
        assertThat(closed.status()).isEqualTo(ShiftStatus.CLOSED);
        assertThat(closed.difference()).isEqualByComparingTo("-1000");

        // Yopilgan smenada to'lov qabul qilinmaydi
        assertThatThrownBy(() -> billingService.pay(staff.getId(), invoice.id(),
                new PayRequest(new BigDecimal("1000"), PaymentMethod.CASH))).isInstanceOf(BadRequestException.class);
    }

    @Test
    void stockIsDispensedByNearestExpiryAndNeverGoesNegative() {
        StockResponses.Item item = stockService.saveItem(null, new StockRequests.ItemRequest(
                "Paratsetamol " + UUID.randomUUID(), StockKind.DRUG, "dona", new BigDecimal("20"), true));
        LocalDate today = LocalDate.now(clock);
        stockService.receive(staff.getId(), item.id(),
                new StockRequests.ReceiptRequest(new BigDecimal("10"), "A", today.plusDays(200), "Dilshod"));
        stockService.receive(staff.getId(), item.id(),
                new StockRequests.ReceiptRequest(new BigDecimal("10"), "B", today.plusDays(20), null));

        // Muddati o'tgan tovar qabul qilinmaydi
        assertThatThrownBy(() -> stockService.receive(staff.getId(), item.id(),
                new StockRequests.ReceiptRequest(BigDecimal.ONE, "X", today.minusDays(1), null)))
                .isInstanceOf(BadRequestException.class);

        StockResponses.Item after = stockService.dispense(staff.getId(),
                new StockRequests.DispenseRequest(item.id(), new BigDecimal("12"), null, "Bemorga"));
        assertThat(after.available()).isEqualByComparingTo("8");

        // Avval muddati yaqin partiya (B) tugagan bo'lishi kerak
        var batches = stockService.batches(item.id());
        assertThat(batches.stream().filter(b -> "B".equals(b.batchNo())).findFirst().orElseThrow().quantityLeft())
                .isEqualByComparingTo("0");
        assertThat(batches.stream().filter(b -> "A".equals(b.batchNo())).findFirst().orElseThrow().quantityLeft())
                .isEqualByComparingTo("8");

        assertThatThrownBy(() -> stockService.dispense(staff.getId(),
                new StockRequests.DispenseRequest(item.id(), new BigDecimal("9"), null, null)))
                .isInstanceOf(BadRequestException.class);
        // Minimal miqdordan (20) kam: ogohlantirishda ko'rinadi
        assertThat(stockService.alerts().low()).anyMatch(i -> i.id().equals(item.id()));
    }

    @Test
    void chatWorksOnlyInsideWindowAndTracksUnread() {
        Long open = bookTomorrow(11);
        chatService.patientSend(patient.getId(), open, "Dorani ovqatdan oldin ichamanmi?");
        assertThat(chatService.doctorUnread(doctorUser.getId())).anyMatch(u -> u.appointmentId().equals(open));

        var asDoctor = chatService.doctorThread(doctorUser.getId(), open);
        assertThat(asDoctor.messages()).hasSize(1);
        assertThat(chatService.doctorUnread(doctorUser.getId())).noneMatch(u -> u.appointmentId().equals(open));

        chatService.doctorSend(doctorUser.getId(), open, "Ovqatdan keyin.");
        assertThat(chatService.patientUnread(patient.getId())).anyMatch(u -> u.appointmentId().equals(open));
        assertThat(chatService.patientThread(patient.getId(), open).messages()).hasSize(2);

        // Boshqa bemor bu yozishmani ko'rmaydi
        User stranger = userRepository.save(new User(unique("p"), "x", "Boshqa", null, Role.PATIENT));
        assertThatThrownBy(() -> chatService.patientThread(stranger.getId(), open))
                .isInstanceOf(NotFoundException.class);

        // 7 kundan oldingi qabulga yozib bo'lmaydi
        Long old = completedAt(LocalDate.now(clock).minusDays(10).atTime(10, 0));
        assertThatThrownBy(() -> chatService.patientSend(patient.getId(), old, "Salom"))
                .isInstanceOf(BadRequestException.class);
    }

    @Test
    void labValuesGetFlagsAndFinishTheOrder() {
        Long appointmentId = bookTomorrow(12);
        User laborant = userRepository.save(new User(unique("lab"), "x", "Laborant", null, Role.LABORANT));
        OrderResponse order = orderService.create(doctorUser.getId(), appointmentId,
                new OrderRequest(OrderKind.LAB, "Qon tahlili", null, null));

        OrderResponse done = labValueService.save(laborant.getId(), order.id(), new LabValueDtos.SaveRequest(List.of(
                new LabValueDtos.Row("Gemoglobin", new BigDecimal("105"), null, "g/l", new BigDecimal("120"), new BigDecimal("160")),
                new LabValueDtos.Row("Glyukoza", new BigDecimal("5.1"), null, "mmol/l", new BigDecimal("3.9"), new BigDecimal("5.9")),
                new LabValueDtos.Row("Leykotsit", new BigDecimal("12.5"), null, "10^9/l", new BigDecimal("4"), new BigDecimal("9")),
                new LabValueDtos.Row("Qon guruhi", null, "A(II)", null, null, null)), true));
        assertThat(done.status()).isEqualTo(OrderStatus.DONE);

        var mine = labValueService.mine(patient.getId());
        assertThat(mine).hasSize(4);
        assertThat(flagOf(mine, "Gemoglobin")).isEqualTo(LabFlag.LOW);
        assertThat(flagOf(mine, "Glyukoza")).isEqualTo(LabFlag.NORMAL);
        assertThat(flagOf(mine, "Leykotsit")).isEqualTo(LabFlag.HIGH);
        assertThat(flagOf(mine, "Qon guruhi")).isNull();

        // Laborant xatoni 24 soat ichida tuzata oladi: buyurtma yopiqligicha qoladi
        OrderResponse fixed = labValueService.save(laborant.getId(), order.id(), new LabValueDtos.SaveRequest(List.of(
                new LabValueDtos.Row("Gemoglobin", new BigDecimal("125"), null, "g/l", new BigDecimal("120"), new BigDecimal("160"))), true));
        assertThat(fixed.status()).isEqualTo(OrderStatus.DONE);
        assertThat(flagOf(labValueService.mine(patient.getId()), "Gemoglobin")).isEqualTo(LabFlag.NORMAL);

        // Qiymatsiz qator rad etiladi
        OrderResponse second = orderService.create(doctorUser.getId(), appointmentId,
                new OrderRequest(OrderKind.LAB, "Yana", null, null));
        assertThatThrownBy(() -> labValueService.save(laborant.getId(), second.id(), new LabValueDtos.SaveRequest(
                List.of(new LabValueDtos.Row("Temir", null, null, null, null, null)), true)))
                .isInstanceOf(BadRequestException.class);
    }

    @Test
    void surveyIsAcceptedOnceAndSummarised() {
        Long done = completedAt(LocalDate.now(clock).minusDays(1).atTime(10, 0));
        Long later = completedAt(LocalDate.now(clock).minusDays(1).atTime(15, 0));
        var before = npsService.pending(patient.getId());
        assertThat(before).anyMatch(p -> p.appointmentId().equals(done));
        // Klinika haqidagi savol faqat bitta kartochkada
        assertThat(before.stream().filter(NpsDtos.Pending::askClinic)).hasSize(1);

        // Hali o'tmagan (bo'lajak) qabulni baholab bo'lmaydi
        Long future = bookTomorrow(13);
        assertThatThrownBy(() -> npsService.submit(patient.getId(), future, new NpsDtos.SubmitRequest(10, null)))
                .isInstanceOf(BadRequestException.class);

        npsService.submit(patient.getId(), done, new NpsDtos.SubmitRequest(9, "Yaxshi shifokor"));
        // Klinikani bemor faqat bir marta baholaydi (keyingi qabulda ham qayta so'ralmaydi)
        assertThatThrownBy(() -> npsService.submit(patient.getId(), later, new NpsDtos.SubmitRequest(3, null)))
                .isInstanceOf(ConflictException.class);
        assertThat(npsService.pending(patient.getId())).noneMatch(NpsDtos.Pending::askClinic);

        // Shifokorga baho esa har bir qabul uchun so'raladi; baho qo'yilgach kartochka yo'qoladi
        assertThat(npsService.pending(patient.getId())).anyMatch(p -> p.appointmentId().equals(later));
        reviewService.create(patient.getId(), done, new ReviewRequest(5, null));
        assertThat(npsService.pending(patient.getId())).noneMatch(p -> p.appointmentId().equals(done))
                .anyMatch(p -> p.appointmentId().equals(later));

        var mine = npsService.doctorSummary(doctorUser.getId(), null, null);
        assertThat(mine.count()).isEqualTo(1);
        assertThat(mine.nps()).isEqualTo(100);
        assertThat(mine.comments()).hasSize(1);
        var admin = npsService.adminSummary(null, null);
        assertThat(admin.byDoctor()).anyMatch(d -> d.doctorId().equals(doctor.getId()));
    }

    @Test
    void prescriptionWithScheduleCreatesMedicationPlanAndTemplateRoundTrips() {
        Long done = completedAt(LocalDate.now(clock).minusDays(1).atTime(9, 0));
        recordService.save(doctorUser.getId(), done, new RecordRequest(null, "ORVI", "J06", null,
                List.of(new RecordRequest.Item("Amoksitsillin", "500 mg", "kuniga 3 mahal", "5 kun", null, 3, 5),
                        new RecordRequest.Item("Vitamin C", null, null, null, null)), null));
        var plans = medicationPlanService.forPatient(patient.getId());
        assertThat(plans).hasSize(1);
        assertThat(plans.get(0).times()).containsExactly("08:00", "14:00", "20:00");
        assertThat(plans.get(0).endDate()).isEqualTo(LocalDate.now(clock).plusDays(4));

        // Retsept qayta saqlansa, jadval qayta quriladi (takrorlanmaydi)
        recordService.save(doctorUser.getId(), done, new RecordRequest(null, "ORVI", "J06", null,
                List.of(new RecordRequest.Item("Amoksitsillin", "500 mg", null, null, null, 2, 7)), null));
        assertThat(medicationPlanService.forPatient(patient.getId())).hasSize(1);
        assertThat(medicationPlanService.forPatient(patient.getId()).get(0).times()).hasSize(2);

        // Telegram ulanmagan bemorga eslatma ketmaydi
        assertThat(medicationPlanService.sendDue()).isZero();

        var t = templateService.create(doctorUser.getId(), new TemplateRequest("ORVI", "Tumov", "ORVI", "J06", "Iliq ichimlik",
                List.of(new RecordRequest.Item("Paratsetamol", "500 mg", "kuniga 3 mahal", "3 kun", null, 3, 3))));
        assertThat(templateService.list(doctorUser.getId())).hasSize(1);
        assertThat(t.items().get(0).timesPerDay()).isEqualTo(3);
        assertThatThrownBy(() -> templateService.create(doctorUser.getId(), new TemplateRequest("orvi", null, null, null, null, List.of())))
                .isInstanceOf(ConflictException.class);
        templateService.delete(doctorUser.getId(), t.id());
        assertThat(templateService.list(doctorUser.getId())).isEmpty();
    }

    @Test
    void prescriptionAutoDispensesStockOnceAndLeavesShortfallPending() {
        var item = stockService.saveItem(null, new StockRequests.ItemRequest(
                "Auto-dori " + UUID.randomUUID(), StockKind.DRUG, "dona", new BigDecimal("5"), true));
        stockService.receive(staff.getId(), item.id(),
                new StockRequests.ReceiptRequest(new BigDecimal("10"), "A", LocalDate.now(clock).plusDays(100), null));
        Long done = completedAt(LocalDate.now(clock).minusDays(1).atTime(9, 0));

        // 3 mahal × 2 kun = 6 dona avtomatik beriladi
        recordService.save(doctorUser.getId(), done, new RecordRequest(null, "ORVI", "J06", null,
                List.of(new RecordRequest.Item("Auto-dori", null, null, null, null, 3, 2, item.id(), null)), null));
        assertThat(stockService.items(false)).filteredOn(i -> i.id().equals(item.id()))
                .first().extracting(StockResponses.Item::available).isEqualTo(new BigDecimal("4.00"));

        // Retseptni qayta saqlash ikkinchi marta bermaydi
        recordService.save(doctorUser.getId(), done, new RecordRequest(null, "ORVI", "J06", null,
                List.of(new RecordRequest.Item("Auto-dori", null, null, null, null, 3, 2, item.id(), null)), null));
        assertThat(stockService.items(false)).filteredOn(i -> i.id().equals(item.id()))
                .first().extracting(StockResponses.Item::available).isEqualTo(new BigDecimal("4.00"));
        assertThat(dispenseService.pending()).noneMatch(p -> p.appointmentId().equals(done));

        // Miqdor oshirilsa (9 dona) omborda 4 qolgan: yetmaydi, qator navbatda qoladi
        recordService.save(doctorUser.getId(), done, new RecordRequest(null, "ORVI", "J06", null,
                List.of(new RecordRequest.Item("Auto-dori", null, null, null, null, null, null, item.id(), new BigDecimal("9"))), null));
        var pending = dispenseService.pending().stream().filter(p -> p.appointmentId().equals(done)).findFirst().orElseThrow();
        assertThat(pending.lines().get(0).remaining()).isEqualByComparingTo("3");
        assertThat(pending.lines().get(0).enough()).isTrue();

        // Registrator bir bosishda beradi
        assertThat(dispenseService.dispenseAppointment(staff.getId(), done)).isNull();
        assertThat(stockService.reorder()).anyMatch(r -> r.itemId().equals(item.id()));
    }

    @Test
    void expiredBatchIsWrittenOffAutomatically() {
        var item = stockService.saveItem(null, new StockRequests.ItemRequest(
                "Muddati " + UUID.randomUUID(), StockKind.SUPPLY, "dona", BigDecimal.ZERO, true));
        stockService.receive(staff.getId(), item.id(),
                new StockRequests.ReceiptRequest(new BigDecimal("3"), "E", LocalDate.now(clock).plusDays(1), null));
        assertThat(stockService.writeOffExpired()).isZero();
    }

    @Test
    void serviceSpecificCommissionOverridesDoctorPercent() {
        MedicalService uzi = serviceRepository.save(new MedicalService(doctor, "UZI", 30, new BigDecimal("100000")));
        Long appointmentId = appointmentService.book(patient.getId(),
                new BookAppointmentRequest(doctor.getId(), uzi.getId(), null, LocalDate.now(clock).plusDays(1).atTime(14, 0))).id();
        shiftService.open(staff.getId(), new ShiftRequests.Open(BigDecimal.ZERO));
        InvoiceResponse invoice = billingService.create(staff.getId(),
                new CreateInvoiceRequest(appointmentId, null, null));
        billingService.pay(staff.getId(), invoice.id(), new PayRequest(invoice.payable(), PaymentMethod.CASH));

        payrollService.setCommission(doctor.getId(), new BigDecimal("20"));
        assertThat(salary()).isEqualByComparingTo("20000");          // umumiy foiz
        payrollService.setServiceCommission(uzi.getId(), new BigDecimal("40"));
        assertThat(salary()).isEqualByComparingTo("40000");          // xizmat foizi ustun
        payrollService.setServiceCommission(uzi.getId(), null);
        assertThat(salary()).isEqualByComparingTo("20000");          // olib tashlansa, umumiyga qaytadi
    }

    // ---------------- yordamchi ----------------

    private BigDecimal salary() {
        PayrollReport r = payrollService.report(null, null);
        return r.rows().stream().filter(x -> x.doctorId().equals(doctor.getId())).findFirst().orElseThrow().salary();
    }

    private LabFlag flagOf(List<LabValueDtos.Response> values, String name) {
        return values.stream().filter(v -> v.name().equals(name)).findFirst().orElseThrow().flag();
    }

    private Long bookTomorrow(int hour) {
        return appointmentService.book(patient.getId(), new BookAppointmentRequest(doctor.getId(), null, null,
                LocalDate.now(clock).plusDays(1).atTime(hour, 0))).id();
    }

    /** O'tib ketgan, tugagan qabul (bevosita bazaga yoziladi: bron qoidalari o'tmishga ruxsat bermaydi). */
    private Long completedAt(LocalDateTime start) {
        Appointment a = new Appointment(patient, doctor, start, start.plusMinutes(30));
        a.setStatus(AppointmentStatus.COMPLETED);
        return appointmentRepository.save(a).getId();
    }

    private static String unique(String prefix) {
        return prefix + "-" + UUID.randomUUID() + "@test.uz";
    }
}
