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
import uz.klinika.appointment.AppointmentQueryService;
import uz.klinika.appointment.AppointmentRepository;
import uz.klinika.appointment.AppointmentService;
import uz.klinika.appointment.AppointmentStatus;
import uz.klinika.catalog.CatalogDtos;
import uz.klinika.catalog.MedicalService;
import uz.klinika.catalog.MedicalServiceRepository;
import uz.klinika.catalog.MedicalServiceService;
import uz.klinika.catalog.ServiceCatalogService;
import uz.klinika.catalog.ServiceRequest;
import uz.klinika.common.ConflictException;
import uz.klinika.doctor.Doctor;
import uz.klinika.doctor.DoctorRepository;
import uz.klinika.nps.NpsDtos;
import uz.klinika.nps.NpsService;
import uz.klinika.specialty.SpecialtyRepository;
import uz.klinika.stock.StockKind;
import uz.klinika.stock.StockRequests;
import uz.klinika.stock.StockResponses;
import uz.klinika.stock.StockService;
import uz.klinika.user.Role;
import uz.klinika.user.User;
import uz.klinika.user.UserRepository;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** 10-bosqich: baholar sahifasi, xizmatlar katalogi, ombor narxlari, shifokorning qabullar tarixi. Docker kerak. */
@SpringBootTest
@ActiveProfiles("test")
@Testcontainers
class Stage10IntegrationTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    @Autowired ServiceCatalogService catalogService;
    @Autowired MedicalServiceService medicalServiceService;
    @Autowired MedicalServiceRepository medicalServiceRepository;
    @Autowired NpsService npsService;
    @Autowired StockService stockService;
    @Autowired AppointmentService appointmentService;
    @Autowired AppointmentQueryService appointmentQueryService;
    @Autowired AppointmentRepository appointmentRepository;
    @Autowired UserRepository userRepository;
    @Autowired DoctorRepository doctorRepository;
    @Autowired SpecialtyRepository specialtyRepository;
    @Autowired Clock clock;

    User patient;
    User doctorUser;
    Doctor doctor;
    Doctor second;

    @BeforeEach
    void setUp() {
        patient = userRepository.save(new User(unique("p"), "x", "Karimova Dilnoza", null, Role.PATIENT));
        doctorUser = userRepository.save(new User(unique("d"), "x", "Aziz Karimov", null, Role.DOCTOR));
        doctor = doctor(doctorUser);
        second = doctor(userRepository.save(new User(unique("d2"), "x", "Nodir Aliyev", null, Role.DOCTOR)));
    }

    @Test
    void npsSummaryWithCommentsWorksForAdminAndDoctor() {
        Long done = completed(LocalDate.now(clock).minusDays(1).atTime(10, 0));
        npsService.submit(patient.getId(), done, new NpsDtos.SubmitRequest(10, "Juda yaxshi"));
        // Ilgari izohlar so'rovida "< ?ORDER BY" bo'lib, PostgreSQL xato berardi: sahifa umuman ochilmasdi
        var admin = npsService.adminSummary(null, null);
        assertThat(admin.comments()).anyMatch(c -> c.comment().equals("Juda yaxshi"));
        var mine = npsService.doctorSummary(doctorUser.getId(), null, null);
        assertThat(mine.comments()).extracting(NpsDtos.Comment::comment).containsExactly("Juda yaxshi");
    }

    @Test
    void catalogServiceCanBeCreatedAndDoctorsAttachedOrDetached() {
        String name = "UZI-" + UUID.randomUUID().toString().substring(0, 8);
        CatalogDtos.Entry entry = catalogService.create(new CatalogDtos.CreateRequest(name, 40,
                new BigDecimal("150000"), List.of(doctor.getId())));
        assertThat(entry.doctors()).extracting(CatalogDtos.DoctorLink::doctorId).containsExactly(doctor.getId());
        assertThatThrownBy(() -> catalogService.create(new CatalogDtos.CreateRequest(name.toLowerCase(), 40,
                BigDecimal.TEN, List.of()))).isInstanceOf(ConflictException.class);

        // Ikkinchi shifokorni ulash, birinchisini chiqarish (yozuv qoladi, yashiriladi)
        entry = catalogService.setDoctors(entry.id(), List.of(second.getId()));
        assertThat(entry.doctors()).anyMatch(d -> d.doctorId().equals(second.getId()) && d.active());
        assertThat(entry.doctors()).anyMatch(d -> d.doctorId().equals(doctor.getId()) && !d.active());
        assertThat(medicalServiceService.activeForDoctor(doctor.getId())).noneMatch(s -> s.name().equals(name));

        // Nom va narx hammaga
        entry = catalogService.update(entry.id(), new CatalogDtos.UpdateRequest(name + " yurak", 45,
                new BigDecimal("180000"), true));
        assertThat(entry.doctors()).allMatch(d -> d.price().compareTo(new BigDecimal("180000")) == 0
                && d.durationMinutes() == 45);
        assertThat(entry.doctors()).hasSize(2);

        // Shifokor sahifasidan qo'shilgan xizmat ham katalogga nomi bo'yicha bog'lanadi (bazadagi trigger)
        medicalServiceService.create(doctor.getId(), new ServiceRequest(" " + name.toLowerCase() + " YURAK ", 30,
                new BigDecimal("200000")));
        Long catalogId = entry.id();
        List<MedicalService> rows = medicalServiceRepository.findByCatalogId(catalogId);
        assertThat(rows).hasSize(3);
        assertThat(catalogService.list()).filteredOn(e -> e.id().equals(catalogId)).hasSize(1);
    }

    @Test
    void stockItemHasPriceAndBatchCostGivesStockValue() {
        StockResponses.Item item = stockService.saveItem(null, new StockRequests.ItemRequest(
                "Paratsetamol-" + UUID.randomUUID(), StockKind.DRUG, "tabletka", BigDecimal.ONE, true, new BigDecimal("1500")));
        assertThat(item.price()).isEqualByComparingTo("1500");
        item = stockService.receive(doctorUser.getId(), item.id(), new StockRequests.ReceiptRequest(new BigDecimal("10"),
                "A1", LocalDate.now(clock).plusDays(300), "Dorixona", new BigDecimal("900")));
        assertThat(item.stockCost()).isEqualByComparingTo("9000");
    }

    @Test
    void doctorSeesAllPastAppointmentsWithFilters() {
        Long done = completed(LocalDate.now(clock).minusDays(40).atTime(9, 0));
        Appointment cancelled = new Appointment(patient, doctor, LocalDate.now(clock).minusDays(3).atTime(11, 0),
                LocalDate.now(clock).minusDays(3).atTime(11, 30));
        cancelled.setStatus(AppointmentStatus.CANCELLED);
        appointmentRepository.save(cancelled);

        var all = appointmentQueryService.doctorHistory(doctorUser.getId(), null, null, null, null, 0, 20);
        assertThat(all.content()).extracting(a -> a.id()).contains(done, cancelled.getId());
        // Yangilari birinchi
        assertThat(all.content().get(0).id()).isEqualTo(cancelled.getId());

        assertThat(appointmentQueryService.doctorHistory(doctorUser.getId(), AppointmentStatus.CANCELLED, null, null, null, 0, 20)
                .content()).extracting(a -> a.id()).containsExactly(cancelled.getId());
        assertThat(appointmentQueryService.doctorHistory(doctorUser.getId(), null, "dilnoza", null, null, 0, 20)
                .content()).hasSize(2);
        assertThat(appointmentQueryService.doctorHistory(doctorUser.getId(), null, "yo'q-bunday", null, null, 0, 20)
                .content()).isEmpty();
        assertThat(appointmentQueryService.doctorHistory(doctorUser.getId(), null, null,
                LocalDate.now(clock).minusDays(10), null, 0, 20).content()).extracting(a -> a.id())
                .containsExactly(cancelled.getId());
    }

    private Doctor doctor(User user) {
        Doctor d = new Doctor();
        d.setUser(user);
        d.setSpecialty(specialtyRepository.findAll().get(0));
        d.setSlotMinutes(30);
        return doctorRepository.save(d);
    }

    private Long completed(LocalDateTime start) {
        Appointment a = new Appointment(patient, doctor, start, start.plusMinutes(30));
        a.setStatus(AppointmentStatus.COMPLETED);
        return appointmentRepository.save(a).getId();
    }

    private static String unique(String prefix) {
        return prefix + "-" + UUID.randomUUID() + "@test.uz";
    }
}
