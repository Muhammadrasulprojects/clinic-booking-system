package uz.klinika.schedule;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import uz.klinika.common.BadRequestException;
import uz.klinika.common.NotFoundException;
import uz.klinika.doctor.Doctor;
import uz.klinika.doctor.DoctorRepository;

import java.time.Duration;
import java.time.DayOfWeek;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class ScheduleService {

    private final WorkingHoursRepository workingHoursRepository;
    private final DoctorRepository doctorRepository;

    @Transactional(readOnly = true)
    public List<WorkingHoursDto> getForDoctor(Long doctorId) {
        return workingHoursRepository.findByDoctorId(doctorId).stream()
                .sorted(Comparator.comparing(WorkingHours::getDayOfWeek))
                .map(WorkingHoursDto::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<WorkingHoursDto> getForDoctorUser(Long userId) {
        return getForDoctor(doctorByUser(userId).getId());
    }

    /** Admin istalgan shifokorning jadvalini o'zgartira oladi. Qoidalar bir xil. */
    @Transactional
    public List<WorkingHoursDto> replaceForDoctor(Long doctorId, ScheduleRequest req) {
        Doctor doctor = doctorRepository.findById(doctorId)
                .orElseThrow(() -> new NotFoundException("Shifokor topilmadi"));
        return replace(doctor, req);
    }

    private List<WorkingHoursDto> replace(Doctor doctor, ScheduleRequest req) {
        validate(req.days(), doctor.getSlotMinutes());

        workingHoursRepository.deleteAllByDoctorId(doctor.getId());
        workingHoursRepository.saveAll(req.days().stream()
                .map(d -> new WorkingHours(doctor, d.dayOfWeek(), d.startTime(), d.endTime()))
                .toList());
        return getForDoctor(doctor.getId());
    }

    /** So'rov yuborilganda jadval qoidalarini oldindan tekshirish (saqlamaydi). */
    @Transactional(readOnly = true)
    public void check(Long doctorId, ScheduleRequest req) {
        Doctor doctor = doctorRepository.findById(doctorId)
                .orElseThrow(() -> new NotFoundException("Shifokor topilmadi"));
        validate(req.days(), doctor.getSlotMinutes());
    }

    private void validate(List<WorkingHoursDto> days, int slotMinutes) {
        Set<DayOfWeek> seen = EnumSet.noneOf(DayOfWeek.class);
        for (WorkingHoursDto d : days) {
            if (!seen.add(d.dayOfWeek())) {
                throw new BadRequestException(d.dayOfWeek() + " kuni ikki marta ko'rsatilgan");
            }
            if (!d.endTime().isAfter(d.startTime())) {
                throw new BadRequestException(d.dayOfWeek() + ": tugash vaqti boshlanishidan keyin bo'lishi kerak");
            }
            if (Duration.between(d.startTime(), d.endTime()).toMinutes() < slotMinutes) {
                throw new BadRequestException(d.dayOfWeek() + ": ish vaqti bitta qabul ("
                        + slotMinutes + " daqiqa) uchun ham yetmaydi");
            }
        }
    }

    private Doctor doctorByUser(Long userId) {
        return doctorRepository.findByUserId(userId)
                .orElseThrow(() -> new NotFoundException("Shifokor profili topilmadi"));
    }
}
