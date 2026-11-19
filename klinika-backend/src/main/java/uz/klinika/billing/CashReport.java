package uz.klinika.billing;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/** Bir kunlik kassa: jami, to'lov turi bo'yicha, kassir bo'yicha va har bir to'lov. */
public record CashReport(
        LocalDate date,
        BigDecimal total,
        Map<PaymentMethod, BigDecimal> byMethod,
        List<CashierTotal> byCashier,
        List<Row> payments
) {
    public record CashierTotal(String name, BigDecimal total) {
    }

    public record Row(Long id, Long invoiceId, String patientName, BigDecimal amount, PaymentMethod method,
                      LocalDateTime paidAt, String receivedByName, String note) {
    }
}
