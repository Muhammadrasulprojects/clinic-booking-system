package uz.klinika;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import uz.klinika.appointment.Appointment;
import uz.klinika.appointment.AppointmentRepository;
import uz.klinika.appointment.AppointmentService;
import uz.klinika.appointment.AppointmentStatus;
import uz.klinika.appointment.BookAppointmentRequest;
import uz.klinika.appointment.RescheduleRequest;
import uz.klinika.catalog.MedicalService;
import uz.klinika.catalog.MedicalServiceRepository;
import uz.klinika.common.BadRequestException;
import uz.klinika.common.ConflictException;
import uz.klinika.common.NotFoundException;
import uz.klinika.doctor.Doctor;
import uz.klinika.doctor.DoctorRepository;
import uz.klinika.family.FamilyMemberRequest;
import uz.klinika.family.FamilyService;
import uz.klinika.family.Relation;
import uz.klinika.lab.LabResultService;
import uz.klinika.queue.QueueService;
import uz.klinika.record.RecordRequest;
import uz.klinika.record.RecordService;
import uz.klinika.review.ReviewRequest;
import uz.klinika.review.ReviewService;
import uz.klinika.schedule.WorkingHours;
import uz.klinika.schedule.WorkingHoursRepository;
import uz.klinika.specialty.SpecialtyRepository;
import uz.klinika.stats.StatsService;
import uz.klinika.timeoff.TimeOff;
import uz.klinika.timeoff.TimeOffRepository;
import uz.klinika.user.Role;
import uz.klinika.user.User;
import uz.klinika.user.UserRepository;
import uz.klinika.waitlist.WaitlistRequest;
import uz.klinika.waitlist.WaitlistService;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Haqiqiy PostgreSQL (Docker konteynerda) bilan integratsion test.
 * Ishga tushirish uchun Docker ishlab turishi kerak: mvn test
 */
@SpringBootTest
@ActiveProfiles("test")
@Testcontainers
class AppointmentBookingIntegrationTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    @Autowired AppointmentService appointmentService;
    @Autowired AppointmentRepository appointmentRepository;
    @Autowired DoctorRepository doctorRepository;
    @Autowired UserRepository userRepository;
    @Autowired SpecialtyRepository specialtyRepository;
    @Autowired WorkingHoursRepository workingHoursRepository;
    @Autowired TimeOffRepository timeOffRepository;
    @Autowired ReviewService reviewService;
    @Autowired StatsService statsService;
    @Autowired MedicalServiceRepository medicalServiceRepository;
    @Autowired QueueService queueService;
    @Autowired RecordService recordService;
    @Autowired FamilyService familyService;
    @Autowired WaitlistService waitlistService;
    @Autowired LabResultService labResultService;
    @Autowired JdbcTemplate jdbcTemplate;
    @Autowired Clock clock;

    Doctor doctor;
    LocalDateTime tomorrowAt10;

    @BeforeEach
    void setUp() {
        User doctorUser = userRepository.save(new User(unique("doc"), "x", "Test Doctor", null, Role.DOCTOR));
        doctor = new Doctor();
        doctor.setUser(doctorUser);
        doctor.setSpecialty(specialtyRepository.findAll().get(0));
        doctor.setSlotMinutes(30);
        doctor = doctorRepository.save(doctor);

        // Testning qaysi kunda ishga tushishidan qat'i nazar: shifokor har kuni 09:00-18:00 ishlaydi
        for (DayOfWeek day : DayOfWeek.values()) {
            workingHoursRepository.save(new WorkingHours(doctor, day, LocalTime.of(9, 0), LocalTime.of(18, 0)));
        }
        tomorrowAt10 = LocalDate.now(clock).plusDays(1).atTime(10, 0);
    }

    @Test
    void bookingSameSlotTwice_secondGetsConflict() {
        Long p1 = patient();
        Long p2 = patient();

        appointmentService.book(p1, new BookAppointmentRequest(doctor.getId(), null, null, tomorrowAt10));

        assertThatThrownBy(() -> appointmentService.book(p2, new BookAppointmentRequest(doctor.getId(), null, null, tomorrowAt10)))
                .isInstanceOf(ConflictException.class);
    }

    @Test
    void concurrentBookings_onlyOneSucceeds() throws Exception {
        int threads = 8;
        List<Long> patients = new ArrayList<>();
        for (int i = 0; i < threads; i++) patients.add(patient());

        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch startSignal = new CountDownLatch(1);
        List<Future<Boolean>> results = new ArrayList<>();

        for (Long patientId : patients) {
            Callable<Boolean> task = () -> {
                startSignal.await(); // barcha oqimlar bir vaqtda boshlaydi
                try {
                    appointmentService.book(patientId, new BookAppointmentRequest(doctor.getId(), null, null, tomorrowAt10.plusHours(1)));
                    return true;
                } catch (ConflictException e) {
                    return false;
                }
            };
            results.add(pool.submit(task));
        }
        startSignal.countDown();

        int success = 0;
        for (Future<Boolean> f : results) if (f.get()) success++;
        pool.shutdown();

        assertThat(success).isEqualTo(1);
        long saved = appointmentRepository.findActiveOverlapping(
                doctor.getId(), tomorrowAt10.plusHours(1), tomorrowAt10.plusHours(1).plusMinutes(30), 0L).size();
        assertThat(saved).isEqualTo(1);
    }

    @Test
    void cannotBookInThePast() {
        LocalDateTime yesterday = LocalDate.now(clock).minusDays(1).atTime(10, 0);
        assertThatThrownBy(() -> appointmentService.book(patient(), new BookAppointmentRequest(doctor.getId(), null, null, yesterday)))
                .isInstanceOf(BadRequestException.class);
    }

    @Test
    void cannotBookOutsideWorkingHours() {
        LocalDateTime night = tomorrowAt10.withHour(20);
        assertThatThrownBy(() -> appointmentService.book(patient(), new BookAppointmentRequest(doctor.getId(), null, null, night)))
                .isInstanceOf(BadRequestException.class);
    }

    @Test
    void cannotBookMisalignedSlot() {
        LocalDateTime misaligned = tomorrowAt10.plusMinutes(10); // 10:10, slotlar 30 daqiqalik
        assertThatThrownBy(() -> appointmentService.book(patient(), new BookAppointmentRequest(doctor.getId(), null, null, misaligned)))
                .isInstanceOf(BadRequestException.class);
    }

    @Test
    void cannotBookDuringTimeOff() {
        timeOffRepository.save(new TimeOff(doctor, tomorrowAt10.toLocalDate(), tomorrowAt10.toLocalDate(), "Ta'til"));
        assertThatThrownBy(() -> appointmentService.book(patient(), new BookAppointmentRequest(doctor.getId(), null, null, tomorrowAt10)))
                .isInstanceOf(BadRequestException.class);
    }

    @Test
    void rescheduleMovesAppointmentAndFreesOldSlot() {
        Long p1 = patient();
        var booked = appointmentService.book(p1, new BookAppointmentRequest(doctor.getId(), null, null, tomorrowAt10));
        appointmentService.reschedule(p1, booked.id(), new RescheduleRequest(tomorrowAt10.plusHours(2)));

        // Eski vaqt bo'shadi: boshqa bemor yozila oladi
        appointmentService.book(patient(), new BookAppointmentRequest(doctor.getId(), null, null, tomorrowAt10));
    }

    @Test
    void reviewOnlyOnceAndOnlyForCompletedAppointment() {
        Long p1 = patient();
        var pending = appointmentService.book(p1, new BookAppointmentRequest(doctor.getId(), null, null, tomorrowAt10));
        assertThatThrownBy(() -> reviewService.create(p1, pending.id(), new ReviewRequest(5, "Zo'r")))
                .isInstanceOf(BadRequestException.class);

        // O'tgan, o'tkazilgan qabulni to'g'ridan-to'g'ri bazaga yozamiz
        LocalDateTime past = LocalDate.now(clock).minusDays(2).atTime(10, 0);
        Appointment done = new Appointment(userRepository.findById(p1).orElseThrow(), doctor, past, past.plusMinutes(30));
        done.setStatus(AppointmentStatus.COMPLETED);
        appointmentRepository.save(done);

        reviewService.create(p1, done.getId(), new ReviewRequest(5, "Juda yaxshi shifokor"));
        assertThatThrownBy(() -> reviewService.create(p1, done.getId(), new ReviewRequest(4, null)))
                .isInstanceOf(ConflictException.class);
        assertThat(reviewService.summaries(List.of(doctor.getId())).get(doctor.getId()).count()).isEqualTo(1);
    }

    @Test
    void statsCountsAppointmentsByStatus() {
        appointmentService.book(patient(), new BookAppointmentRequest(doctor.getId(), null, null, tomorrowAt10.plusHours(4)));
        var stats = statsService.compute(LocalDate.now(clock), LocalDate.now(clock).plusDays(1));
        assertThat(stats.totalAppointments()).isGreaterThanOrEqualTo(1);
        assertThat(stats.daily()).hasSize(2);
    }

    @Test
    void longServiceBlocksFollowingSlots() {
        // 60 daqiqalik xizmat 10:00 da boshlansa, 10:30 dagi slot ham band bo'ladi
        MedicalService uzi = medicalServiceRepository.save(
                new MedicalService(doctor, "UZI", 60, BigDecimal.valueOf(250_000)));
        LocalDateTime at14 = tomorrowAt10.withHour(14);

        var booked = appointmentService.book(patient(), new BookAppointmentRequest(doctor.getId(), uzi.getId(), null, at14));
        assertThat(booked.endAt()).isEqualTo(at14.plusMinutes(60));
        assertThat(booked.price()).isEqualByComparingTo("250000");

        assertThatThrownBy(() -> appointmentService.book(patient(),
                new BookAppointmentRequest(doctor.getId(), null, null, at14.plusMinutes(30))))
                .isInstanceOf(ConflictException.class);
    }

    @Test
    void checkInOnlyForTodaysAppointments() {
        var tomorrow = appointmentService.book(patient(),
                new BookAppointmentRequest(doctor.getId(), null, null, tomorrowAt10.withHour(16)));
        assertThatThrownBy(() -> queueService.checkIn(tomorrow.id())).isInstanceOf(BadRequestException.class);
    }

    @Test
    void medicalRecordWithPrescriptionProducesPdf() {
        Long p1 = patient();
        LocalDateTime past = LocalDate.now(clock).minusDays(1).atTime(10, 0);
        Appointment done = new Appointment(userRepository.findById(p1).orElseThrow(), doctor, past, past.plusMinutes(30));
        done.setStatus(AppointmentStatus.COMPLETED);
        appointmentRepository.save(done);
        Long doctorUserId = doctor.getUser().getId();

        var saved = recordService.save(doctorUserId, done.getId(), new RecordRequest(
                "Bosh og'rig'i", "Birlamchi arterial gipertenziya", "I10", "Tuzni kamaytirish",
                List.of(new RecordRequest.Item("Amlodipin", "5 mg", "kuniga 1 mahal", "30 kun", null)), null));
        assertThat(saved.items()).hasSize(1);

        // Qayta saqlash yozuvni yangilaydi, retsept qatorlari to'liq almashtiriladi
        var updated = recordService.save(doctorUserId, done.getId(), new RecordRequest(
                null, "Birlamchi arterial gipertenziya", "I10", null, List.of(), null));
        assertThat(updated.id()).isEqualTo(saved.id());
        assertThat(updated.items()).isEmpty();

        byte[] pdf = recordService.pdfForPatient(p1, done.getId());
        assertThat(new String(pdf, 0, 4, StandardCharsets.US_ASCII)).isEqualTo("%PDF");

        // Boshqa bemor bu hujjatni ola olmaydi
        Long stranger = patient();
        assertThatThrownBy(() -> recordService.pdfForPatient(stranger, done.getId()))
                .isInstanceOf(NotFoundException.class);
    }

    @Test
    void lockedRecordNeedsReasonAndKeepsOldVersion() {
        Long p1 = patient();
        LocalDateTime past = LocalDate.now(clock).minusDays(3).atTime(10, 0);
        Appointment done = new Appointment(userRepository.findById(p1).orElseThrow(), doctor, past, past.plusMinutes(30));
        done.setStatus(AppointmentStatus.COMPLETED);
        appointmentRepository.save(done);
        Long doctorUserId = doctor.getUser().getId();

        var saved = recordService.save(doctorUserId, done.getId(),
                new RecordRequest(null, "O'tkir bronxit", "J20", null, List.of(), null));
        assertThat(saved.locked()).isFalse();

        // Yozuv 2 kun oldin yaratilgandek qilamiz: erkin tahrir muddati (24 soat) o'tgan
        jdbcTemplate.update("update medical_records set created_at = created_at - interval '2 days' where id = ?", saved.id());

        var changed = new RecordRequest(null, "Pnevmoniya", "J18", null, List.of(), null);
        assertThatThrownBy(() -> recordService.save(doctorUserId, done.getId(), changed))
                .isInstanceOf(BadRequestException.class);

        var amended = recordService.save(doctorUserId, done.getId(),
                new RecordRequest(null, "Pnevmoniya", "J18", null, List.of(), "Rentgen natijasi bo'yicha aniqlashtirildi"));
        assertThat(amended.locked()).isTrue();
        assertThat(amended.amendments()).hasSize(1);

        var revisions = recordService.revisions(doctorUserId, done.getId());
        assertThat(revisions).hasSize(1);
        assertThat(revisions.get(0).before().path("diagnosis").asText()).isEqualTo("O'tkir bronxit");
    }

    @Test
    void familyMemberBookingUsesMemberNameAndIsOwnerScoped() {
        Long parent = patient();
        var child = familyService.create(parent, new FamilyMemberRequest(
                "Test Bola", LocalDate.now(clock).minusYears(6), Relation.CHILD));

        var booked = appointmentService.book(parent,
                new BookAppointmentRequest(doctor.getId(), null, child.id(), tomorrowAt10.withHour(11)));
        assertThat(booked.patientName()).isEqualTo("Test Bola");
        assertThat(booked.familyMemberId()).isEqualTo(child.id());

        // Boshqa akkaunt birovning oila a'zosi nomidan yozila olmaydi
        Long stranger = patient();
        assertThatThrownBy(() -> appointmentService.book(stranger,
                new BookAppointmentRequest(doctor.getId(), null, child.id(), tomorrowAt10.withHour(12))))
                .isInstanceOf(NotFoundException.class);

        // Qabuli bor a'zo o'chirilmaydi
        assertThatThrownBy(() -> familyService.delete(parent, child.id())).isInstanceOf(ConflictException.class);
    }

    @Test
    void waitlistOnlyForFullyBookedDay() {
        Long p1 = patient();
        LocalDate day = tomorrowAt10.toLocalDate();
        // Bo'sh vaqt bor kunga kutishga yozilib bo'lmaydi
        assertThatThrownBy(() -> waitlistService.join(p1, new WaitlistRequest(doctor.getId(), day)))
                .isInstanceOf(BadRequestException.class);

        // Kunni to'liq band qilamiz: 09:00-18:00 bitta uzun qabul
        Appointment full = new Appointment(userRepository.findById(patient()).orElseThrow(), doctor,
                day.atTime(9, 0), day.atTime(18, 0));
        appointmentRepository.save(full);

        var entry = waitlistService.join(p1, new WaitlistRequest(doctor.getId(), day));
        assertThat(waitlistService.mine(p1)).hasSize(1);
        assertThatThrownBy(() -> waitlistService.join(p1, new WaitlistRequest(doctor.getId(), day)))
                .isInstanceOf(ConflictException.class);

        waitlistService.leave(p1, entry.id());
        assertThat(waitlistService.mine(p1)).isEmpty();
    }

    @Test
    void labResultUploadChecksFileTypeAndOwnership() {
        Long p1 = patient();
        Appointment a = appointmentRepository.save(new Appointment(
                userRepository.findById(p1).orElseThrow(), doctor, tomorrowAt10.withHour(15), tomorrowAt10.withHour(15).plusMinutes(30)));
        Long doctorUserId = doctor.getUser().getId();

        byte[] png = {(byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A, 1, 2, 3};
        var uploaded = labResultService.uploadByDoctor(doctorUserId, a.getId(), "Umumiy qon tahlili",
                new MockMultipartFile("file", "qon.png", "image/png", png));
        assertThat(uploaded.contentType()).isEqualTo("image/png");

        // Kengaytmasi .pdf, lekin ichi boshqa narsa: rad etiladi
        assertThatThrownBy(() -> labResultService.uploadByDoctor(doctorUserId, a.getId(), "Soxta",
                new MockMultipartFile("file", "virus.pdf", "application/pdf", "MZ-not-a-pdf".getBytes())))
                .isInstanceOf(BadRequestException.class);

        assertThat(labResultService.mine(p1)).hasSize(1);
        assertThat(labResultService.downloadMine(p1, uploaded.id()).data()).isEqualTo(png);

        Long stranger = patient();
        assertThatThrownBy(() -> labResultService.downloadMine(stranger, uploaded.id()))
                .isInstanceOf(NotFoundException.class);

        // 16.12: shifokor "o'chirsa" — ro'yxatlardan yashiriladi, lekin fayl saqlanadi; admin ko'radi va qaytaradi
        labResultService.deleteByDoctor(doctorUserId, uploaded.id());
        assertThat(labResultService.mine(p1)).isEmpty();
        assertThat(labResultService.deleted()).anyMatch(d -> d.id().equals(uploaded.id()));
        assertThat(labResultService.deletedFile(uploaded.id()).data()).isEqualTo(png);
        labResultService.restore(uploaded.id());
        assertThat(labResultService.mine(p1)).hasSize(1);
        assertThat(labResultService.deleted()).noneMatch(d -> d.id().equals(uploaded.id()));
    }

    private Long patient() {
        return userRepository.save(new User(unique("patient"), "x", "Test Patient", null, Role.PATIENT)).getId();
    }

    private static String unique(String prefix) {
        return prefix + "-" + UUID.randomUUID() + "@test.uz";
    }
}
