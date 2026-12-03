package uz.klinika.schedule;

import uz.klinika.common.World;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import uz.klinika.appointment.Appointment;
import uz.klinika.appointment.AppointmentRepository;
import uz.klinika.catalog.MedicalService;
import uz.klinika.catalog.MedicalServiceRepository;
import uz.klinika.common.BadRequestException;
import uz.klinika.common.NotFoundException;
import uz.klinika.config.AppProperties;
import uz.klinika.doctor.Doctor;
import uz.klinika.doctor.DoctorRepository;
import uz.klinika.timeoff.TimeOffRepository;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Bo'sh vaqtlar bazada saqlanmaydi. Ular har safar hisoblanadi:
 * ish jadvali bo'yicha barcha boshlanish vaqtlari MINUS band qilinganlar MINUS o'tib ketganlar.
 *
 * Boshlanish vaqtlari shifokorning "jadval qadami" (slotMinutes) bo'yicha joylashadi,
 * qabul qancha davom etishi esa tanlangan xizmatga bog'liq (masalan, konsultatsiya 30, UZI 45 daqiqa).
 */
@Service
@RequiredArgsConstructor
public class SlotService {

    private final DoctorRepository doctorRepository;
    private final World world;
    private final WorkingHoursRepository workingHoursRepository;
    private final AppointmentRepository appointmentRepository;
    private final TimeOffRepository timeOffRepository;
    private final MedicalServiceRepository serviceRepository;
    private final AppProperties props;
    private final Clock clock;

    /** serviceId null bo'lsa, davomiylik sifatida shifokorning jadval qadami olinadi. */
    @Transactional(readOnly = true)
    public List<SlotResponse> availableSlots(Long doctorId, LocalDate date, Long serviceId) {
        Doctor doctor = doctorRepository.findById(doctorId)
                .filter(Doctor::isActive)
                .orElseThrow(() -> new NotFoundException("Shifokor topilmadi"));
        world.check(doctor.getUser());
        MedicalService service = resolveService(doctor, serviceId);
        int duration = service != null ? service.getDurationMinutes() : doctor.getSlotMinutes();

        LocalDate today = LocalDate.now(clock);
        if (date.isBefore(today) || date.isAfter(today.plusDays(props.booking().maxDaysAhead()))) {
            return List.of();
        }
        if (timeOffRepository.isOff(doctorId, date)) {
            return List.of(); // ta'til yoki bloklangan kun
        }
        WorkingHours hours = workingHoursRepository.findByDoctorIdAndDayOfWeek(doctorId, date.getDayOfWeek())
                .orElse(null);
        if (hours == null) {
            return List.of(); // haftalik dam olish kuni
        }

        List<Appointment> busy = appointmentRepository.findActiveOverlapping(
                doctorId, date.atStartOfDay(), date.plusDays(1).atStartOfDay(), 0L);

        LocalDateTime now = LocalDateTime.now(clock);
        int step = doctor.getSlotMinutes();
        LocalDateTime dayEnd = date.atTime(hours.getEndTime());
        List<SlotResponse> result = new ArrayList<>();

        for (LocalDateTime start = date.atTime(hours.getStartTime());
             !start.plusMinutes(duration).isAfter(dayEnd);
             start = start.plusMinutes(step)) {

            LocalDateTime end = start.plusMinutes(duration);
            if (!start.isAfter(now)) continue;

            LocalDateTime s = start;
            boolean taken = busy.stream()
                    .anyMatch(a -> a.getStartAt().isBefore(end) && a.getEndAt().isAfter(s));
            if (!taken) result.add(new SlotResponse(start, end));
        }
        return result;
    }

    /**
     * Shifokorning xizmatini topadi. serviceId berilmasa, birinchi faol xizmat (odatda konsultatsiya),
     * xizmatlari umuman bo'lmasa null qaytadi.
     */
    @Transactional(readOnly = true)
    public MedicalService resolveService(Doctor doctor, Long serviceId) {
        if (serviceId == null) {
            return serviceRepository.findByDoctorIdAndActiveTrueOrderByIdAsc(doctor.getId()).stream()
                    .findFirst().orElse(null);
        }
        return serviceRepository.findById(serviceId)
                .filter(s -> s.getDoctor().getId().equals(doctor.getId()))
                .orElseThrow(() -> new NotFoundException("Xizmat topilmadi"));
    }

    /**
     * Band qilishdan oldin vaqt to'g'riligini tekshiradi: shifokor shu kuni ishlaydimi,
     * qabul to'liq ish soatlari ichiga sig'adimi va jadval qadamiga to'g'ri keladimi.
     */
    @Transactional(readOnly = true)
    public void assertValidSlot(Doctor doctor, LocalDateTime startAt, int durationMinutes) {
        if (startAt.getSecond() != 0 || startAt.getNano() != 0) {
            throw new BadRequestException("Vaqt daqiqa aniqligida bo'lishi kerak");
        }
        if (timeOffRepository.isOff(doctor.getId(), startAt.toLocalDate())) {
            throw new BadRequestException("Shifokor bu kuni ishlamaydi (ta'til yoki dam olish kuni)");
        }
        WorkingHours hours = workingHoursRepository
                .findByDoctorIdAndDayOfWeek(doctor.getId(), startAt.getDayOfWeek())
                .orElseThrow(() -> new BadRequestException("Shifokor bu kuni ishlamaydi"));

        int startMin = minutes(startAt.toLocalTime());
        int workStart = minutes(hours.getStartTime());
        int workEnd = minutes(hours.getEndTime());

        if (startMin < workStart || startMin + durationMinutes > workEnd) {
            throw new BadRequestException("Tanlangan vaqt shifokorning ish vaqtidan tashqarida");
        }
        if ((startMin - workStart) % doctor.getSlotMinutes() != 0) {
            throw new BadRequestException("Tanlangan vaqt jadvaldagi slot boshlanishiga to'g'ri kelmaydi");
        }
    }

    private static int minutes(LocalTime t) {
        return t.getHour() * 60 + t.getMinute();
    }
}
