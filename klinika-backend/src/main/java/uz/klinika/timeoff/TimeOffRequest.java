package uz.klinika.timeoff;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

/**
 * cancelExisting=false: shu kunlarda faol qabullar bo'lsa, 409 qaytadi (shifokor ogohlantiriladi).
 * cancelExisting=true: o'sha qabullar bekor qilinadi va davr saqlanadi.
 */
public record TimeOffRequest(
        @NotNull LocalDate startDate,
        @NotNull LocalDate endDate,
        @Size(max = 200) String reason,
        boolean cancelExisting
) {
}
