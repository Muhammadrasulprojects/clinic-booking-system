package uz.klinika;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.jdbc.core.JdbcTemplate;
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
import uz.klinika.billing.ShiftRequests;
import uz.klinika.billing.ShiftService;
import uz.klinika.catalog.MedicalService;
import uz.klinika.catalog.MedicalServiceRepository;
import uz.klinika.certificate.CertificateDtos;
import uz.klinika.certificate.CertificateService;
import uz.klinika.certificate.CertificateType;
import uz.klinika.changerequest.ChangeRequestDtos;
import uz.klinika.changerequest.ChangeRequestService;
import uz.klinika.changerequest.RequestStatus;
import uz.klinika.common.BadRequestException;
import uz.klinika.common.ConflictException;
import uz.klinika.common.NotFoundException;
import uz.klinika.crm.CrmDtos;
import uz.klinika.crm.CrmService;
import uz.klinika.doctor.Doctor;
import uz.klinika.doctor.DoctorRepository;
import uz.klinika.health.HealthDtos;
import uz.klinika.health.HealthProfileService;
import uz.klinika.promo.PromoDtos;
import uz.klinika.promo.PromoService;
import uz.klinika.referral.ReferralDtos;
import uz.klinika.referral.ReferralService;
import uz.klinika.schedule.ScheduleRequest;
import uz.klinika.schedule.ScheduleService;
import uz.klinika.schedule.WorkingHours;
import uz.klinika.schedule.WorkingHoursDto;
import uz.klinika.schedule.WorkingHoursRepository;
import uz.klinika.servicepackage.PackageDtos;
import uz.klinika.servicepackage.PackageService;
import uz.klinika.specialty.Specialty;
import uz.klinika.specialty.SpecialtyRepository;
import uz.klinika.timeoff.TimeOffRequest;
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

/** 6-bosqich: so'rovlar, sog'liq profili, ma'lumotnoma, yo'llanma, paket, promo, CRM. Docker kerak. */
@SpringBootTest
@ActiveProfiles("test")
@Testcontainers
class Stage6IntegrationTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    @Autowired AppointmentService appointmentService;
    @Autowired AppointmentRepository appointmentRepository;
    @Autowired BillingService billingService;
    @Autowired ShiftService shiftService;
    @Autowired ChangeRequestService changeRequestService;
    @Autowired ScheduleService scheduleService;
    @Autowired HealthProfileService healthService;
    @Autowired CertificateService certificateService;
    @Autowired ReferralService referralService;
    @Autowired PackageService packageService;
    @Autowired PromoService promoService;
    @Autowired CrmService crmService;
    @Autowired DoctorRepository doctorRepository;
    @Autowired UserRepository userRepository;
    @Autowired SpecialtyRepository specialtyRepository;
    @Autowired WorkingHoursRepository workingHoursRepository;
    @Autowired MedicalServiceRepository serviceRepository;
    @Autowired JdbcTemplate jdbc;
    @Autowired Clock clock;

    Doctor doctor;
    User doctorUser;
    User admin;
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
        admin = userRepository.save(new User(unique("admin"), "x", "Admin", null, Role.ADMIN));
        staff = userRepository.save(new User(unique("staff"), "x", "Kassir", null, Role.RECEPTIONIST));
        patient = userRepository.save(new User(unique("patient"), "x", "Aliyev Valijon", "+998901234567", Role.PATIENT));
    }

    @Test
    void doctorScheduleAndTimeOffChangesNeedAdminApproval() {
        var days = List.of(new WorkingHoursDto(DayOfWeek.MONDAY, LocalTime.of(10, 0), LocalTime.of(14, 0)));
        ChangeRequestDtos.Response req = changeRequestService.submitSchedule(doctorUser.getId(), new ScheduleRequest(days));
        assertThat(req.status()).isEqualTo(RequestStatus.PENDING);
        // Tasdiqlanmaguncha jadval o'zgarmaydi
        assertThat(scheduleService.getForDoctor(doctor.getId())).hasSize(7);

        // Yangi jadval so'rovi eskisini almashtiradi
        ChangeRequestDtos.Response second = changeRequestService.submitSchedule(doctorUser.getId(), new ScheduleRequest(days));
        assertThat(changeRequestService.mine(doctorUser.getId()))
                .filteredOn(r -> r.id().equals(req.id())).first().extracting(ChangeRequestDtos.Response::status)
                .isEqualTo(RequestStatus.CANCELLED);

        changeRequestService.approve(admin.getId(), second.id(), new ChangeRequestDtos.Decision(false, "Ma'qul"));
        assertThat(scheduleService.getForDoctor(doctor.getId())).hasSize(1);
        // Qayta ko'rib chiqib bo'lmaydi
        assertThatThrownBy(() -> changeRequestService.reject(admin.getId(), second.id(), new ChangeRequestDtos.Rejection("kech")))
                .isInstanceOf(ConflictException.class);

        // Ta'til: faol qabul bo'lsa, admin tasdiqlashda cancelExisting tanlaydi
        Long appointmentId = bookTomorrow(10);
        LocalDate d = LocalDate.now(clock).plusDays(1);
        ChangeRequestDtos.Response off = changeRequestService.submitTimeOff(doctorUser.getId(), new TimeOffRequest(d, d, "Oila", false));
        assertThat(changeRequestService.list(RequestStatus.PENDING)).anyMatch(r -> r.id().equals(off.id()) && r.affected() == 1);
        assertThatThrownBy(() -> changeRequestService.approve(admin.getId(), off.id(), new ChangeRequestDtos.Decision(false, null)))
                .isInstanceOf(ConflictException.class);
        changeRequestService.approve(admin.getId(), off.id(), new ChangeRequestDtos.Decision(true, null));
        assertThat(appointmentRepository.findById(appointmentId).orElseThrow().getStatus()).isEqualTo(AppointmentStatus.CANCELLED);

        // Rad etish sababi bilan
        ChangeRequestDtos.Response other = changeRequestService.submitTimeOff(doctorUser.getId(),
                new TimeOffRequest(d.plusDays(10), d.plusDays(12), null, false));
        assertThat(changeRequestService.reject(admin.getId(), other.id(), new ChangeRequestDtos.Rejection("Band")).status())
                .isEqualTo(RequestStatus.REJECTED);
    }

    @Test
    void healthProfileIsPerPersonAndDoctorNeedsPriorVisit() {
        healthService.save(patient.getId(), null, patient.getId(), new HealthDtos.Request(LocalDate.of(1990, 5, 3), "MALE", "A",
                "POSITIVE", 178, new BigDecimal("80.5"), "Penitsillin", "Gipertoniya", null, null));
        HealthDtos.Response mine = healthService.get(patient.getId(), null);
        assertThat(mine.allergies()).isEqualTo("Penitsillin");
        assertThat(mine.filled()).isTrue();

        // Shu akkaunt bilan qabuli yo'q shifokor ko'ra olmaydi
        assertThatThrownBy(() -> healthService.getForDoctor(doctorUser.getId(), patient.getId(), null))
                .isInstanceOf(NotFoundException.class);
        completedAt(LocalDate.now(clock).minusDays(1).atTime(9, 0));
        assertThat(healthService.getForDoctor(doctorUser.getId(), patient.getId(), null).bloodGroup()).isEqualTo("A");
    }

    @Test
    void certificateIsIssuedVerifiedMaskedAndRevoked() {
        Long done = completedAt(LocalDate.now(clock).minusDays(1).atTime(9, 0));
        assertThatThrownBy(() -> certificateService.issue(doctorUser.getId(), done,
                new CertificateDtos.IssueRequest(CertificateType.SICK_LEAVE, null, null, null, null, false, "uz")))
                .isInstanceOf(BadRequestException.class);
        LocalDate from = LocalDate.now(clock);
        CertificateDtos.Response c = certificateService.issue(doctorUser.getId(), done,
                new CertificateDtos.IssueRequest(CertificateType.SICK_LEAVE, null, null, from, from.plusDays(2), false, "uz"));
        assertThat(c.number()).startsWith("BM-" + LocalDate.now(clock).getYear());
        assertThat(c.body()).contains("3 kun");

        var v = certificateService.verify(c.token());
        assertThat(v.valid()).isTrue();
        assertThat(v.personMasked()).isEqualTo("A***** V*****");
        assertThat(certificateService.pdfForPatient(patient.getId(), c.id())).startsWith("%PDF".getBytes());
        assertThat(certificateService.verify("noto'g'ri").found()).isFalse();

        certificateService.revokeByDoctor(doctorUser.getId(), c.id(), "Xato");
        assertThat(certificateService.verify(c.token()).valid()).isFalse();
    }

    @Test
    void referralBecomesBookedWhenPatientBooksThatSpecialty() {
        Long done = completedAt(LocalDate.now(clock).minusDays(1).atTime(9, 0));
        Specialty other = specialtyRepository.findAll().get(1);
        ReferralDtos.Response r = referralService.create(doctorUser.getId(), done,
                new ReferralDtos.CreateRequest(other.getId(), null, "EKG kerak", true));
        assertThat(r.status()).isEqualTo("OPEN");
        assertThat(referralService.openForReception()).anyMatch(x -> x.id().equals(r.id()));

        Doctor second = doctorFor(other);
        appointmentService.book(patient.getId(), new BookAppointmentRequest(second.getId(), null, null,
                LocalDate.now(clock).plusDays(2).atTime(11, 0)));
        assertThat(referralService.mine(patient.getId())).filteredOn(x -> x.id().equals(r.id()))
                .first().extracting(ReferralDtos.Response::status).isEqualTo("BOOKED");
    }

    @Test
    void packageSaleUseReleaseAndRefund() {
        MedicalService uzi = serviceRepository.save(new MedicalService(doctor, "UZI-" + UUID.randomUUID(), 30, new BigDecimal("100000")));
        shiftService.open(staff.getId(), new ShiftRequests.Open(BigDecimal.ZERO));
        PackageDtos.Catalog pack = packageService.save(null, new PackageDtos.SaveRequest("Paket " + UUID.randomUUID(), null,
                new BigDecimal("250000"), 90, true, List.of(new PackageDtos.ItemRequest(uzi.getId(), 3))));
        assertThat(pack.regularPrice()).isEqualByComparingTo("300000");

        PackageDtos.Owned owned = packageService.sell(staff.getId(), new PackageDtos.SellRequest(pack.id(), patient.getId(), null, PaymentMethod.CASH));
        assertThat(owned.remaining()).isEqualTo(3);
        // Paket sotuvi smena kassasiga kiradi
        assertThat(shiftService.current(staff.getId()).orElseThrow().expectedCash()).isEqualByComparingTo("250000");

        Long appointmentId = appointmentService.book(patient.getId(),
                new BookAppointmentRequest(doctor.getId(), uzi.getId(), null, LocalDate.now(clock).plusDays(1).atTime(12, 0))).id();
        InvoiceResponse invoice = billingService.create(staff.getId(), new CreateInvoiceRequest(appointmentId, null, null));
        assertThat(packageService.applicableTo(invoice.id())).hasSize(1);
        // PACKAGE usulini qo'lda tanlab bo'lmaydi
        assertThatThrownBy(() -> billingService.pay(staff.getId(), invoice.id(), new PayRequest(BigDecimal.TEN, PaymentMethod.PACKAGE)))
                .isInstanceOf(BadRequestException.class);

        InvoiceResponse paid = packageService.apply(staff.getId(), invoice.id(), owned.id());
        assertThat(paid.status()).isEqualTo(InvoiceStatus.PAID);
        assertThat(packageService.forPatient(patient.getId()).get(0).remaining()).isEqualTo(2);
        // Paket orqali to'lov kassadagi naqd pulga ta'sir qilmaydi
        assertThat(shiftService.current(staff.getId()).orElseThrow().expectedCash()).isEqualByComparingTo("250000");

        InvoiceResponse back = packageService.release(staff.getId(), invoice.id());
        assertThat(back.status()).isEqualTo(InvoiceStatus.UNPAID);
        assertThat(packageService.forPatient(patient.getId()).get(0).remaining()).isEqualTo(3);

        // Ishlatilmagan ulush qaytariladi: 250000 (hammasi qolgan)
        var refund = packageService.refund(staff.getId(), owned.id(), "Fikri o'zgardi");
        assertThat(refund.refunded()).isEqualByComparingTo("250000");
        assertThat(refund.pack().status()).isEqualTo("REFUNDED");
        assertThat(shiftService.current(staff.getId()).orElseThrow().expectedCash()).isEqualByComparingTo("0");
    }

    @Test
    void promoCodeAppliesOncePerPatientAndInviteRewardsBothSides() {
        shiftService.open(staff.getId(), new ShiftRequests.Open(BigDecimal.ZERO));
        String code = "TEST" + UUID.randomUUID().toString().substring(0, 6).toUpperCase();
        promoService.save(null, new PromoDtos.SaveRequest(code, "Test", "PERCENT", new BigDecimal("10"), null,
                new BigDecimal("5000"), null, null, null, true, true));

        Long a1 = bookTomorrow(10);
        InvoiceResponse inv = billingService.create(staff.getId(), new CreateInvoiceRequest(a1, new BigDecimal("100000"), null));
        promoService.apply(inv.id(), code.toLowerCase());
        InvoiceResponse after = billingService.get(inv.id());
        assertThat(after.discount()).isEqualByComparingTo("5000"); // 10% = 10000, lekin cheklov 5000
        assertThatThrownBy(() -> promoService.apply(inv.id(), code)).isInstanceOf(ConflictException.class);

        promoService.remove(inv.id());
        assertThat(billingService.get(inv.id()).discount()).isEqualByComparingTo("0");
        promoService.apply(inv.id(), code);

        // Bir bemor ikkinchi hisobda xuddi shu kodni ishlata olmaydi
        Long a2 = bookTomorrow(11);
        InvoiceResponse inv2 = billingService.create(staff.getId(), new CreateInvoiceRequest(a2, new BigDecimal("100000"), null));
        assertThatThrownBy(() -> promoService.apply(inv2.id(), code)).isInstanceOf(BadRequestException.class);

        // Do'st taklifi: taklif qilingan bemor birinchi marta to'lasa, ikkalasiga kupon beriladi
        PromoDtos.Invite invite = promoService.invite(patient.getId());
        assertThat(invite.code()).hasSize(8);
        User friend = userRepository.save(new User(unique("friend"), "x", "Do'st", null, Role.PATIENT));
        promoService.attachInviter(friend.getId(), invite.code());
        Appointment fa = new Appointment(friend, doctor, LocalDate.now(clock).plusDays(3).atTime(10, 0), LocalDate.now(clock).plusDays(3).atTime(10, 30));
        fa.setStatus(AppointmentStatus.CONFIRMED);
        Long fid = appointmentRepository.save(fa).getId();
        InvoiceResponse finv = billingService.create(staff.getId(), new CreateInvoiceRequest(fid, new BigDecimal("80000"), null));
        billingService.pay(staff.getId(), finv.id(), new PayRequest(finv.payable(), PaymentMethod.CASH));
        assertThat(promoService.invite(friend.getId()).coupons()).hasSize(1);
        PromoDtos.Invite after2 = promoService.invite(patient.getId());
        assertThat(after2.invited()).isEqualTo(1);
        assertThat(after2.coupons()).anyMatch(c -> "REFERRAL_INVITER".equals(c.source()));
    }

    @Test
    void crmListsLapsedPatientsAndLogsContacts() {
        completedAt(LocalDate.now(clock).minusDays(200).atTime(9, 0));
        List<CrmDtos.Row> lapsed = crmService.segment("LAPSED", 180);
        assertThat(lapsed).anyMatch(r -> r.patientId().equals(patient.getId()));

        crmService.log(staff.getId(), new CrmDtos.ContactRequest(patient.getId(), "CALL", "NO_ANSWER", "LAPSED", "Javob bermadi",
                LocalDate.now(clock).plusDays(2)));
        assertThat(crmService.segment("LAPSED", 180)).filteredOn(r -> r.patientId().equals(patient.getId()))
                .first().extracting(CrmDtos.Row::lastContactOutcome).isEqualTo("NO_ANSWER");
        assertThat(crmService.contacts(patient.getId())).hasSize(1);

        // Telegram ulanmagan bemorga xabar yuborib bo'lmaydi
        assertThatThrownBy(() -> crmService.sendMessage(staff.getId(), new CrmDtos.MessageRequest(patient.getId(), "Salom", "LAPSED")))
                .isInstanceOf(BadRequestException.class);
        assertThat(crmService.summary(180).counts()).containsKeys("LAPSED", "BIRTHDAY", "DEBT");
    }

    // ---------------- yordamchi ----------------

    private Doctor doctorFor(Specialty specialty) {
        User u = userRepository.save(new User(unique("doc2"), "x", "Second Doctor", null, Role.DOCTOR));
        Doctor d = new Doctor();
        d.setUser(u);
        d.setSpecialty(specialty);
        d.setSlotMinutes(30);
        d = doctorRepository.save(d);
        for (DayOfWeek day : DayOfWeek.values()) {
            workingHoursRepository.save(new WorkingHours(d, day, LocalTime.of(9, 0), LocalTime.of(18, 0)));
        }
        return d;
    }

    private Long bookTomorrow(int hour) {
        return appointmentService.book(patient.getId(), new BookAppointmentRequest(doctor.getId(), null, null,
                LocalDate.now(clock).plusDays(1).atTime(hour, 0))).id();
    }

    private Long completedAt(LocalDateTime start) {
        Appointment a = new Appointment(patient, doctor, start, start.plusMinutes(30));
        a.setStatus(AppointmentStatus.COMPLETED);
        return appointmentRepository.save(a).getId();
    }

    private static String unique(String prefix) {
        return prefix + "-" + UUID.randomUUID() + "@test.uz";
    }
}
