package uz.klinika.report;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/** Admin hisoboti: bir davr uchun daromad, yuklama, xizmatlar, kelmaganlar va bemorlar. */
public record ReportSummary(
        LocalDate from,
        LocalDate to,
        BigDecimal revenue,                 // davrda qabul qilingan to'lovlar
        BigDecimal billed,                  // davrdagi qabullar bo'yicha chegirmadan keyingi hisob summasi
        BigDecimal discounts,
        BigDecimal outstandingDebt,         // hozirgi umumiy qarz (davrga bog'liq emas)
        Map<String, BigDecimal> revenueByMethod,
        Appointments appointments,
        Patients patients,
        List<DayRevenue> daily,
        List<DoctorRow> doctors,
        List<ServiceRow> services
) {
    public record Appointments(long total, long completed, long noShow, long cancelled, long upcoming,
                               double noShowPercent) {
    }

    /** newPatients: klinikaga birinchi marta shu davrda kelganlar. */
    public record Patients(long active, long newPatients, long returning) {
    }

    public record DayRevenue(LocalDate date, BigDecimal amount) {
    }

    public record DoctorRow(Long doctorId, String doctorName, String specialty, long appointments, long completed,
                            long noShow, BigDecimal revenue) {
    }

    public record ServiceRow(String name, long count, BigDecimal billed) {
    }
}
