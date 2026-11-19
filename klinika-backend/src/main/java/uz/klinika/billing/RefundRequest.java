package uz.klinika.billing;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record RefundRequest(
        @NotNull @DecimalMin(value = "0.01", message = "Qaytarish summasi 0 dan katta bo'lsin") BigDecimal amount,
        @NotNull PaymentMethod method,
        @NotBlank(message = "Qaytarish sababini yozing") @Size(max = 300) String reason
) {
}
