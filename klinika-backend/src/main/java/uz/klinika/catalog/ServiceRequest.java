package uz.klinika.catalog;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record ServiceRequest(
        @NotBlank(message = "Nomi kiritilmagan") @Size(max = 150) String name,
        @NotNull @Min(value = 5, message = "Kamida 5 daqiqa") @Max(value = 480, message = "Ko'pi bilan 480 daqiqa")
        Integer durationMinutes,
        @NotNull(message = "Narx kiritilmagan") @DecimalMin(value = "0", message = "Narx manfiy bo'lmasin")
        BigDecimal price
) {
}
