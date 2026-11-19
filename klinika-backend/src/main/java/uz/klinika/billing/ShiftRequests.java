package uz.klinika.billing;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public final class ShiftRequests {

    private ShiftRequests() {
    }

    public record Open(@NotNull @DecimalMin(value = "0", message = "Boshlang'ich naqd manfiy bo'lmasin") BigDecimal openingCash) {
    }

    public record Close(@NotNull @DecimalMin(value = "0", message = "Sanalgan naqd manfiy bo'lmasin") BigDecimal countedCash,
                        @Size(max = 300) String note) {
    }
}
