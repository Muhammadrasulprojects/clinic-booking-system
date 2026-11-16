package uz.klinika.review;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record ReviewRequest(
        @NotNull(message = "Bahoni tanlang") @Min(1) @Max(5) Integer rating,
        @Size(max = 1000, message = "Izoh 1000 belgidan oshmasin") String comment
) {
}
