package uz.klinika.billing;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

public record PayRequest(
        @NotNull @DecimalMin(value = "0.01", message = "To'lov summasi 0 dan katta bo'lsin") BigDecimal amount,
        @NotNull PaymentMethod method
) {
}
