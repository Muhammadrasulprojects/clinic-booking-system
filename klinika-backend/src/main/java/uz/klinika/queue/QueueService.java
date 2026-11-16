package uz.klinika.queue;

import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import uz.klinika.appointment.Appointment;
import uz.klinika.appointment.AppointmentRepository;
import uz.klinika.appointment.AppointmentResponse;
import uz.klinika.appointment.AppointmentStatus;
import uz.klinika.common.BadRequestException;
import uz.klinika.common.ConflictException;
import uz.klinika.common.NotFoundException;
import uz.klinika.doctor.Doctor;
import uz.klinika.doctor.DoctorRepository;

import java.sql.Date;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;

@Service
@RequiredArgsConstructor
public class QueueService {

    private final AppointmentRepository appointmentRepository;
    private final DoctorRepository doctorRepository;
    private final JdbcTemplate jdbcTemplate;
    private final ApplicationEventPublisher events;
    private final Clock clock;

    /** Registrator: bemor klinikaga keldi. Navbat raqami beriladi. */
    @Transactional
    public AppointmentResponse checkIn(Long appointmentId) {
        Appointment a = appointmentRepository.findWithDetailsById(appointmentId)
                .orElseThrow(() -> new NotFoundException("Qabul topilmadi"));
        LocalDate today = LocalDate.now(clock);

        if (!a.getStatus().isActive()) {
            throw new BadRequestException("Bu qabul faol emas (holati: " + a.getStatus() + ")");
        }
        if (!a.getStartAt().toLocalDate().equals(today)) {
            throw new BadRequestException("Faqat bugungi qabulga kelganini belgilash mumkin");
        }
        if (a.getCheckedInAt() != null) {
            throw new ConflictException("Bemor allaqachon navbatda: " + AppointmentResponse.ticket(a.getQueueNumber()));
        }

        a.setQueueNumber(nextNumber(today));
        a.setCheckedInAt(LocalDateTime.now(clock));
        a.setStatus(AppointmentStatus.CONFIRMED); // bemor kelgan: alohida tasdiq kerak emas
        events.publishEvent(new QueueChangedEvent());
        return AppointmentResponse.from(a);
    }

    /** Shifokor: navbatdagi bemorni xonaga chaqirish. Qayta bosilsa, ekranda yana yuqoriga chiqadi. */
    @Transactional
    public AppointmentResponse call(Long doctorUserId, Long appointmentId) {
        Doctor doctor = doctorRepository.findByUserId(doctorUserId)
                .orElseThrow(() -> new NotFoundException("Shifokor profili topilmadi"));
        Appointment a = appointmentRepository.findWithDetailsById(appointmentId)
                .filter(x -> x.getDoctor().getId().equals(doctor.getId()))
                .orElseThrow(() -> new NotFoundException("Qabul topilmadi"));

        if (a.getCheckedInAt() == null) {
            throw new BadRequestException("Bemor hali klinikaga kelmagan");
        }
        if (!a.getStatus().isActive()) {
            throw new BadRequestException("Bu qabul allaqachon yakunlangan");
        }
        a.setCalledAt(LocalDateTime.now(clock));
        events.publishEvent(new QueueChangedEvent());
        return AppointmentResponse.from(a);
    }

    @Transactional(readOnly = true)
    public QueueBoard board() {
        LocalDate today = LocalDate.now(clock);
        List<Appointment> queue = appointmentRepository.findQueue(today.atStartOfDay(), today.plusDays(1).atStartOfDay());

        List<QueueBoard.Entry> nowServing = queue.stream()
                .filter(a -> a.getCalledAt() != null)
                .sorted(Comparator.comparing(Appointment::getCalledAt).reversed())
                .map(QueueService::entry).toList();
        List<QueueBoard.Entry> waiting = queue.stream()
                .filter(a -> a.getCalledAt() == null)
                .map(QueueService::entry).toList();
        return new QueueBoard(LocalDateTime.now(clock), nowServing, waiting);
    }

    /**
     * Shu kun uchun keyingi navbat raqami. Bitta atomik so'rov: ikki registrator bir vaqtda
     * ikki bemorni belgilasa ham, ularga har xil raqam tushadi (max()+1 usulida bunday kafolat yo'q).
     */
    private int nextNumber(LocalDate day) {
        Integer number = jdbcTemplate.queryForObject("""
                INSERT INTO queue_counters (day, last_number) VALUES (?, 1)
                ON CONFLICT (day) DO UPDATE SET last_number = queue_counters.last_number + 1
                RETURNING last_number""", Integer.class, Date.valueOf(day));
        return number == null ? 1 : number;
    }

    private static QueueBoard.Entry entry(Appointment a) {
        return new QueueBoard.Entry(
                AppointmentResponse.ticket(a.getQueueNumber()),
                a.getDoctor().getUser().getFullName(),
                a.getDoctor().getSpecialty().getName(),
                a.getDoctor().getRoom(),
                a.getCalledAt());
    }
}
