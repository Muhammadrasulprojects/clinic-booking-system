package uz.klinika.billing;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** amount manfiy bo'lsa — qaytarish (refund). */
public record PaymentResponse(Long id, BigDecimal amount, PaymentMethod method, LocalDateTime paidAt,
                              String receivedByName, String note) {
    public static PaymentResponse from(Payment p) {
        return new PaymentResponse(p.getId(), p.getAmount(), p.getMethod(), p.getPaidAt(), p.getReceivedByName(),
                p.getNote());
    }
}
