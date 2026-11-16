package uz.klinika.stats;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

public record StatsResponse(
        LocalDate from,
        LocalDate to,
        long totalAppointments,              // bekor qilinganlar ham kiradi
        Map<String, Long> byStatus,          // PENDING, CONFIRMED, COMPLETED, CANCELLED, NO_SHOW
        double cancellationRate,             // bekor qilinganlar / jami, foizda
        double noShowRate,                   // kelmaganlar / (o'tkazilgan + kelmagan), foizda
        long newPatients,
        BigDecimal revenue,                  // o'tkazilgan qabullar narxlari yig'indisi (so'm)
        List<DailyCount> daily,              // har kun uchun (bekor qilinganlarsiz), bo'sh kunlar 0
        List<DoctorStat> topDoctors,         // eng band 5 shifokor
        List<SpecialtyStat> bySpecialty
) {
    public record DailyCount(LocalDate date, long count) {
    }

    public record DoctorStat(Long doctorId, String fullName, String specialty, long appointments, long completed,
                             Double averageRating) {
    }

    public record SpecialtyStat(String name, long appointments) {
    }
}
