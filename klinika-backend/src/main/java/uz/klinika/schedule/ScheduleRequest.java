package uz.klinika.schedule;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

/** Haftalik jadval to'liq almashtiriladi. Ro'yxatda yo'q kunlar = dam olish kuni. */
public record ScheduleRequest(
        @NotNull @Size(max = 7) List<@Valid @NotNull WorkingHoursDto> days
) {
}
