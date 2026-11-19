package uz.klinika.billing;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

/** amount faqat qabulda narx yo'q bo'lsa kerak; narx bo'lsa, undan olinadi. */
public record CreateInvoiceRequest(
        @NotNull Long appointmentId,
        @DecimalMin("0") BigDecimal amount,
        @DecimalMin("0") BigDecimal discount
) {
}
