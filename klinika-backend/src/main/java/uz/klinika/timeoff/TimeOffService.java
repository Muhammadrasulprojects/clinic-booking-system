package uz.klinika.timeoff;

import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import uz.klinika.appointment.Appointment;
import uz.klinika.appointment.AppointmentRepository;
import uz.klinika.appointment.AppointmentStatus;
import uz.klinika.common.BadRequestException;
import uz.klinika.common.ConflictException;
import uz.klinika.common.NotFoundException;
import uz.klinika.doctor.Doctor;
import uz.klinika.doctor.DoctorRepository;
import uz.klinika.notification.AppointmentMailEvent;
import uz.klinika.notification.MailType;

import java.time.Clock;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;

@Service
@RequiredArgsConstructor
public class TimeOffService {

    private static final int MAX_LENGTH_DAYS = 90;

    private final TimeOffRepository timeOffRepository;
    private final DoctorRepository doctorRepository;
    private final AppointmentRepository appointmentRepository;
    private final ApplicationEventPublisher events;
    private final Clock clock;

    @Transactional(readOnly = true)
    public List<TimeOffResponse> upcomingForDoctorUser(Long userId) {
        Doctor doctor = doctorByUser(userId);
        return timeOffRepository
                .findByDoctorIdAndEndDateGreaterThanEqualOrderByStartDateAsc(doctor.getId(), LocalDate.now(clock))
                .stream().map(TimeOffResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public List<DateRange> upcomingPublic(Long doctorId) {
        return timeOffRepository
                .findByDoctorIdAndEndDateGreaterThanEqualOrderByStartDateAsc(doctorId, LocalDate.now(clock))
                .stream().map(DateRange::from).toList();
    }

    @Transactional
    public TimeOffResponse create(Long userId, TimeOffRequest req) {
        Doctor doctor = doctorByUser(userId);
        LocalDate today = LocalDate.now(clock);

        if (req.endDate().isBefore(req.startDate())) {
            throw new BadRequestException("Tugash sanasi boshlanish sanasidan oldin bo'lishi mumkin emas");
        }
        if (req.startDate().isBefore(today)) {
            throw new BadRequestException("O'tgan sanalarni bloklab bo'lmaydi");
        }
        if (ChronoUnit.DAYS.between(req.startDate(), req.endDate()) >= MAX_LENGTH_DAYS) {
            throw new BadRequestException("Bitta davr " + MAX_LENGTH_DAYS + " kundan oshmasin");
        }
        if (timeOffRepository.overlaps(doctor.getId(), req.startDate(), req.endDate())) {
            throw new ConflictException("Bu sanalar boshqa dam olish davri bilan kesishadi");
        }

        // Shu kunlarga allaqachon yozilgan bemorlar bormi?
        List<Appointment> affected = appointmentRepository.findActiveOverlapping(
                        doctor.getId(), req.startDate().atStartOfDay(), req.endDate().plusDays(1).atStartOfDay(), 0L)
                .stream().filter(a -> a.getStatus().isActive()).toList();

        if (!affected.isEmpty()) {
            if (!req.cancelExisting()) {
                throw new ConflictException("Bu kunlarda " + affected.size()
                        + " ta faol qabul bor. Davrni saqlasangiz, ular bekor qilinadi");
            }
            affected.forEach(a -> {
                a.setStatus(AppointmentStatus.CANCELLED);
                events.publishEvent(AppointmentMailEvent.of(MailType.CANCELLED_BY_CLINIC, a));
            });
        }

        String reason = req.reason() == null || req.reason().isBlank() ? null : req.reason().trim();
        return TimeOffResponse.from(timeOffRepository.save(new TimeOff(doctor, req.startDate(), req.endDate(), reason)));
    }

    @Transactional
    public void delete(Long userId, Long timeOffId) {
        Doctor doctor = doctorByUser(userId);
        TimeOff timeOff = timeOffRepository.findById(timeOffId)
                .filter(t -> t.getDoctor().getId().equals(doctor.getId()))
                .orElseThrow(() -> new NotFoundException("Dam olish davri topilmadi"));
        timeOffRepository.delete(timeOff);
    }

    private Doctor doctorByUser(Long userId) {
        return doctorRepository.findByUserId(userId)
                .orElseThrow(() -> new NotFoundException("Shifokor profili topilmadi"));
    }
}
