package uz.klinika.queue;

import uz.klinika.common.World;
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
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class QueueService {

    private final AppointmentRepository appointmentRepository;
    private final World world;
    private final DoctorRepository doctorRepository;
    private final JdbcTemplate jdbcTemplate;
    private final ApplicationEventPublisher events;
    private final Clock clock;

    /** Registrator: bemor klinikaga keldi. Navbat raqami beriladi. */
    @Transactional
    public AppointmentResponse checkIn(Long appointmentId) {
        Appointment a = appointmentRepository.findWithDetailsById(appointmentId)
                .orElseThrow(() -> new NotFoundException("Qabul topilmadi"));
        world.check(a.getPatient());
        LocalDate today = LocalDate.now(clock);

        if (!a.getStatus().isActive()) {
            throw new BadRequestException(a.getStatus().whyClosed());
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

    /** demo: demo dunyo navbati (demo akkauntlar), aks holda haqiqiy klinika navbati (ekrandagi). */
    @Transactional(readOnly = true)
    public QueueBoard board(boolean demo) {
        LocalDate today = LocalDate.now(clock);
        List<Appointment> queue = appointmentRepository.findQueue(today.atStartOfDay(), today.plusDays(1).atStartOfDay(), demo);

        List<QueueBoard.Entry> nowServing = queue.stream()
                .filter(a -> a.getCalledAt() != null)
                .sorted(Comparator.comparing(Appointment::getCalledAt).reversed())
                .map(a -> entry(a, null)).toList();
        List<QueueBoard.Entry> waiting = queue.stream()
                .filter(a -> a.getCalledAt() == null)
                .map(a -> entry(a, minutesAhead(queue, a))).toList();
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

    /** Har bir shifokor uchun bugungi navbat holati va yangi kelgan bemorning taxminiy kutish vaqti. */
    @Transactional(readOnly = true)
    public List<DoctorWait> waits(boolean demo) {
        LocalDate today = LocalDate.now(clock);
        List<Appointment> queue = appointmentRepository.findQueue(today.atStartOfDay(), today.plusDays(1).atStartOfDay(), demo);
        Map<Long, List<Appointment>> byDoctor = new LinkedHashMap<>();
        for (Appointment a : queue) {
            byDoctor.computeIfAbsent(a.getDoctor().getId(), k -> new ArrayList<>()).add(a);
        }
        List<DoctorWait> result = new ArrayList<>();
        byDoctor.forEach((doctorId, list) -> {
            List<Appointment> waiting = list.stream().filter(a -> a.getCalledAt() == null).toList();
            boolean inService = list.stream().anyMatch(a -> a.getCalledAt() != null);
            int minutes = waiting.stream().mapToInt(QueueService::slotMinutes).sum()
                    + (inService ? serviceRemainder(list) : 0);
            result.add(new DoctorWait(doctorId, list.get(0).getDoctor().getUser().getFullName(), waiting.size(),
                    inService, roundUp(minutes)));
        });
        return result;
    }

    /** Shu bemordan oldingi (shu shifokorning) kutayotganlari + xonadagi bemorning yarmi, 5 daqiqaga yaxlitlangan. */
    private static int minutesAhead(List<Appointment> queue, Appointment me) {
        List<Appointment> sameDoctor = queue.stream()
                .filter(b -> b.getDoctor().getId().equals(me.getDoctor().getId())).toList();
        int ahead = sameDoctor.stream()
                .filter(b -> b.getCalledAt() == null && b.getQueueNumber() < me.getQueueNumber())
                .mapToInt(QueueService::slotMinutes).sum();
        boolean inService = sameDoctor.stream().anyMatch(b -> b.getCalledAt() != null);
        return roundUp(ahead + (inService ? serviceRemainder(sameDoctor) : 0));
    }

    /** Xonadagi bemor: qabul vaqtining yarmi qoldi deb olinadi. */
    private static int serviceRemainder(List<Appointment> sameDoctor) {
        return sameDoctor.stream().filter(b -> b.getCalledAt() != null)
                .mapToInt(b -> slotMinutes(b) / 2).max().orElse(0);
    }

    private static int slotMinutes(Appointment a) {
        return (int) Duration.between(a.getStartAt(), a.getEndAt()).toMinutes();
    }

    private static int roundUp(int minutes) {
        return (minutes + 4) / 5 * 5;
    }

    private static QueueBoard.Entry entry(Appointment a, Integer waitMinutes) {
        return new QueueBoard.Entry(
                AppointmentResponse.ticket(a.getQueueNumber()),
                a.getDoctor().getUser().getFullName(),
                a.getDoctor().getSpecialty().getName(),
                a.getDoctor().getRoom() == null ? null : a.getDoctor().getRoom().getName(),
                a.getCalledAt(), waitMinutes);
    }
}
