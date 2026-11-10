package uz.klinika.schedule;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import uz.klinika.appointment.Appointment;
import uz.klinika.appointment.AppointmentRepository;
import uz.klinika.common.BadRequestException;
import uz.klinika.common.NotFoundException;
import uz.klinika.config.AppProperties;
import uz.klinika.doctor.Doctor;
import uz.klinika.doctor.DoctorRepository;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Bo'sh vaqtlar bazada saqlanmaydi. Ular har safar hisoblanadi:
 * ish jadvali bo'yicha barcha slotlar MINUS band qilinganlar MINUS o'tib ketganlar.
 */
@Service
@RequiredArgsConstructor
public class SlotService {

    private final DoctorRepository doctorRepository;
    private final WorkingHoursRepository workingHoursRepository;
    private final AppointmentRepository appointmentRepository;
    private final AppProperties props;
    private final Clock clock;

    @Transactional(readOnly = true)
    public List<SlotResponse> availableSlots(Long doctorId, LocalDate date) {
        Doctor doctor = doctorRepository.findById(doctorId)
                .filter(Doctor::isActive)
                .orElseThrow(() -> new NotFoundException("Shifokor topilmadi"));

        LocalDate today = LocalDate.now(clock);
        if (date.isBefore(today) || date.isAfter(today.plusDays(props.booking().maxDaysAhead()))) {
            return List.of();
        }

        WorkingHours hours = workingHoursRepository.findByDoctorIdAndDayOfWeek(doctorId, date.getDayOfWeek())
                .orElse(null);
        if (hours == null) {
            return List.of(); // dam olish kuni
        }

        List<Appointment> busy = appointmentRepository.findActiveOverlapping(
                doctorId, date.atStartOfDay(), date.plusDays(1).atStartOfDay());

        LocalDateTime now = LocalDateTime.now(clock);
        int slot = doctor.getSlotMinutes();
        LocalDateTime dayEnd = date.atTime(hours.getEndTime());
        List<SlotResponse> result = new ArrayList<>();

        for (LocalDateTime start = date.atTime(hours.getStartTime());
             !start.plusMinutes(slot).isAfter(dayEnd);
             start = start.plusMinutes(slot)) {

            LocalDateTime end = start.plusMinutes(slot);
            if (!start.isAfter(now)) continue;

            LocalDateTime s = start;
            boolean taken = busy.stream()
                    .anyMatch(a -> a.getStartAt().isBefore(end) && a.getEndAt().isAfter(s));
            if (!taken) result.add(new SlotResponse(start, end));
        }
        return result;
    }

    /**
     * Band qilishdan oldin vaqt to'g'riligini tekshiradi:
     * shifokor shu kuni ishlaydimi, vaqt ish soatlari ichidami va slot boshiga to'g'ri keladimi.
     */
    @Transactional(readOnly = true)
    public void assertValidSlot(Doctor doctor, LocalDateTime startAt) {
        if (startAt.getSecond() != 0 || startAt.getNano() != 0) {
            throw new BadRequestException("Vaqt daqiqa aniqligida bo'lishi kerak");
        }
        WorkingHours hours = workingHoursRepository
                .findByDoctorIdAndDayOfWeek(doctor.getId(), startAt.getDayOfWeek())
                .orElseThrow(() -> new BadRequestException("Shifokor bu kuni ishlamaydi"));

        int slot = doctor.getSlotMinutes();
        int startMin = minutes(startAt.toLocalTime());
        int workStart = minutes(hours.getStartTime());
        int workEnd = minutes(hours.getEndTime());

        if (startMin < workStart || startMin + slot > workEnd) {
            throw new BadRequestException("Tanlangan vaqt shifokorning ish vaqtidan tashqarida");
        }
        if ((startMin - workStart) % slot != 0) {
            throw new BadRequestException("Tanlangan vaqt jadvaldagi slot boshlanishiga to'g'ri kelmaydi");
        }
    }

    private static int minutes(LocalTime t) {
        return t.getHour() * 60 + t.getMinute();
    }
}
