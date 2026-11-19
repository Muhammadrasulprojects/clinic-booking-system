package uz.klinika.payroll;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/** Shifokorlar ish haqi: davrda qabul qilingan to'lovlardan shifokor foizi. */
public record PayrollReport(
        LocalDate from,
        LocalDate to,
        BigDecimal totalRevenue,
        BigDecimal totalSalary,
        List<Row> rows
) {
    public record Row(Long doctorId, String doctorName, String specialty, boolean active, long completedVisits,
                      BigDecimal revenue, BigDecimal commissionPercent, BigDecimal salary) {
    }
}
