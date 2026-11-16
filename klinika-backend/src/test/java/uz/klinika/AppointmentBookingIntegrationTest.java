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
import uz.klinika.appointment.AppointmentService;
import uz.klinika.appointment.BookAppointmentRequest;
import uz.klinika.appointment.RescheduleRequest;
import uz.klinika.catalog.MedicalService;
import uz.klinika.catalog.MedicalServiceRepository;
import uz.klinika.queue.QueueService;
import uz.klinika.common.BadRequestException;
import uz.klinika.common.ConflictException;
import uz.klinika.doctor.Doctor;
import uz.klinika.doctor.DoctorRepository;
import uz.klinika.review.ReviewRequest;
import uz.klinika.review.ReviewService;
import uz.klinika.stats.StatsService;
import uz.klinika.schedule.WorkingHours;
import uz.klinika.schedule.WorkingHoursRepository;
import uz.klinika.specialty.SpecialtyRepository;
import uz.klinika.timeoff.TimeOff;
import uz.klinika.timeoff.TimeOffRepository;
import uz.klinika.user.Role;
import uz.klinika.user.User;
import uz.klinika.user.UserRepository;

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

        appointmentService.book(p1, new BookAppointmentRequest(doctor.getId(), null, tomorrowAt10));

        assertThatThrownBy(() -> appointmentService.book(p2, new BookAppointmentRequest(doctor.getId(), null, tomorrowAt10)))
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
                    appointmentService.book(patientId, new BookAppointmentRequest(doctor.getId(), null, tomorrowAt10.plusHours(1)));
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
        assertThatThrownBy(() -> appointmentService.book(patient(), new BookAppointmentRequest(doctor.getId(), null, yesterday)))
                .isInstanceOf(BadRequestException.class);
    }

    @Test
    void cannotBookOutsideWorkingHours() {
        LocalDateTime night = tomorrowAt10.withHour(20);
        assertThatThrownBy(() -> appointmentService.book(patient(), new BookAppointmentRequest(doctor.getId(), null, night)))
                .isInstanceOf(BadRequestException.class);
    }

    @Test
    void cannotBookMisalignedSlot() {
        LocalDateTime misaligned = tomorrowAt10.plusMinutes(10); // 10:10, slotlar 30 daqiqalik
        assertThatThrownBy(() -> appointmentService.book(patient(), new BookAppointmentRequest(doctor.getId(), null, misaligned)))
                .isInstanceOf(BadRequestException.class);
    }

    @Test
    void cannotBookDuringTimeOff() {
        timeOffRepository.save(new TimeOff(doctor, tomorrowAt10.toLocalDate(), tomorrowAt10.toLocalDate(), "Ta'til"));
        assertThatThrownBy(() -> appointmentService.book(patient(), new BookAppointmentRequest(doctor.getId(), null, tomorrowAt10)))
                .isInstanceOf(BadRequestException.class);
    }

    @Test
    void rescheduleMovesAppointmentAndFreesOldSlot() {
        Long p1 = patient();
        var booked = appointmentService.book(p1, new BookAppointmentRequest(doctor.getId(), null, tomorrowAt10));
        appointmentService.reschedule(p1, booked.id(), new RescheduleRequest(tomorrowAt10.plusHours(2)));

        // Eski vaqt bo'shadi: boshqa bemor yozila oladi
        appointmentService.book(patient(), new BookAppointmentRequest(doctor.getId(), null, tomorrowAt10));
    }

    @Test
    void reviewOnlyOnceAndOnlyForCompletedAppointment() {
        Long p1 = patient();
        var pending = appointmentService.book(p1, new BookAppointmentRequest(doctor.getId(), null, tomorrowAt10));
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
        appointmentService.book(patient(), new BookAppointmentRequest(doctor.getId(), null, tomorrowAt10.plusHours(4)));
        var stats = statsService.compute(LocalDate.now(clock), LocalDate.now(clock).plusDays(1));
        assertThat(stats.totalAppointments()).isGreaterThanOrEqualTo(1);
        assertThat(stats.daily()).hasSize(2);
    }

    @Test
    void longServiceBlocksFollowingSlots() {
        // 60 daqiqalik xizmat 10:00 da boshlansa, 10:30 dagi slot ham band bo'ladi
        MedicalService uzi = medicalServiceRepository.save(
                new MedicalService(doctor, "UZI", 60, java.math.BigDecimal.valueOf(250_000)));
        LocalDateTime at14 = tomorrowAt10.withHour(14);

        var booked = appointmentService.book(patient(), new BookAppointmentRequest(doctor.getId(), uzi.getId(), at14));
        assertThat(booked.endAt()).isEqualTo(at14.plusMinutes(60));
        assertThat(booked.price()).isEqualByComparingTo("250000");

        assertThatThrownBy(() -> appointmentService.book(patient(),
                new BookAppointmentRequest(doctor.getId(), null, at14.plusMinutes(30))))
                .isInstanceOf(ConflictException.class);
    }

    @Test
    void checkInOnlyForTodaysAppointments() {
        var tomorrow = appointmentService.book(patient(),
                new BookAppointmentRequest(doctor.getId(), null, tomorrowAt10.withHour(16)));
        assertThatThrownBy(() -> queueService.checkIn(tomorrow.id())).isInstanceOf(BadRequestException.class);
    }

    private Long patient() {
        return userRepository.save(new User(unique("patient"), "x", "Test Patient", null, Role.PATIENT)).getId();
    }

    private static String unique(String prefix) {
        return prefix + "-" + UUID.randomUUID() + "@test.uz";
    }
}
