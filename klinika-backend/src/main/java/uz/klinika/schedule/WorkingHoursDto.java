package uz.klinika.schedule;

import com.fasterxml.jackson.annotation.JsonFormat;
import jakarta.validation.constraints.NotNull;

import java.time.DayOfWeek;
import java.time.LocalTime;

/** Masalan: {"dayOfWeek": "MONDAY", "startTime": "09:00", "endTime": "18:00"} */
public record WorkingHoursDto(
        @NotNull DayOfWeek dayOfWeek,
        @NotNull @JsonFormat(pattern = "HH:mm") LocalTime startTime,
        @NotNull @JsonFormat(pattern = "HH:mm") LocalTime endTime
) {
    public static WorkingHoursDto from(WorkingHours w) {
        return new WorkingHoursDto(w.getDayOfWeek(), w.getStartTime(), w.getEndTime());
    }
}
