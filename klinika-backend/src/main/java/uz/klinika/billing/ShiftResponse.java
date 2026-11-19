package uz.klinika.billing;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Map;

/**
 * Smena hisoboti. byMethod — to'lov turlari bo'yicha sof tushum (qaytarishlar ayirilgan).
 * Ochiq smenada expectedCash hozirgi holat bo'yicha hisoblanadi; difference = sanalgan − kutilgan.
 */
public record ShiftResponse(
        Long id, String cashierName, ShiftStatus status, LocalDateTime openedAt, LocalDateTime closedAt,
        BigDecimal openingCash, BigDecimal expectedCash, BigDecimal countedCash, BigDecimal difference,
        String note, Map<PaymentMethod, BigDecimal> byMethod, BigDecimal total, BigDecimal refunds, long paymentsCount
) {
}
