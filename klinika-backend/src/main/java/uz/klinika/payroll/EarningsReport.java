package uz.klinika.payroll;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/** Shifokorning o'z daromadi (o'z foizi bo'yicha). */
public record EarningsReport(
        LocalDate from,
        LocalDate to,
        BigDecimal commissionPercent,
        long completedVisits,
        BigDecimal revenue,
        BigDecimal salary,
        List<Day> daily
) {
    public record Day(LocalDate date, BigDecimal revenue, BigDecimal salary) {
    }
}
