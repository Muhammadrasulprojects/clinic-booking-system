package uz.klinika.report;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/**
 * Rahbar hisoboti: klinika holati bir sahifada. Har bir ko'rsatkich o'tgan teng davr bilan taqqoslanadi,
 * pastida oddiy tilda yozilgan xulosalar bor.
 */
public record ManagementReport(
        LocalDate from,
        LocalDate to,
        LocalDate prevFrom,
        LocalDate prevTo,
        List<Kpi> kpis,
        List<String> insights,
        List<MonthRow> months,
        List<DoctorRow> doctors,
        Money money,
        Marketing marketing,
        Crm crm,
        List<HeatCell> heatmap
) {
    /**
     * key: mashina uchun nom; value/previous: shu va o'tgan davr qiymati;
     * changePercent: o'zgarish foizi (o'tgan davr 0 bo'lsa null); goodWhenUp: o'sish yaxshimi (rang uchun).
     */
    public record Kpi(String key, String label, BigDecimal value, BigDecimal previous, Double changePercent,
                      String unit, boolean goodWhenUp) {
    }

    /** month: oyning birinchi kuni. revenue: haqiqiy pul (kassa + paket sotuvi). */
    public record MonthRow(LocalDate month, BigDecimal revenue, long visits, long newPatients) {
    }

    public record DoctorRow(Long doctorId, String name, String specialty, long visits,
                            long completed, BigDecimal revenue, BigDecimal averageCheck, double noShowPercent,
                            Double rating, long reviews, double returningPercent) {
    }

    /** byMethod: kassaga tushgan pul (qaytarishlar ayrilgan); PACKAGE alohida, chunki u oldindan to'langan. */
    public record Money(BigDecimal cashIn, Map<String, BigDecimal> byMethod, BigDecimal packageSales,
                        BigDecimal paidFromPackages, BigDecimal refunds, BigDecimal billed, BigDecimal discounts,
                        BigDecimal promoDiscounts, BigDecimal outstandingDebt) {
    }

    public record Marketing(long packagesSold, BigDecimal packagesAmount, long packageServicesUsed,
                            long promoUses, BigDecimal promoDiscount, List<PromoRow> topPromos,
                            long invitedRegistered, long invitedPaid) {
    }

    public record PromoRow(String code, String description, long uses, BigDecimal discount, BigDecimal billed) {
    }

    /** conversionPercent: aloqa qilingan bemorlarning 14 kun ichida qabulga yozilganlari ulushi. */
    public record Crm(long contacts, long patientsContacted, long reached, long noAnswer, long bookedAfter,
                      double conversionPercent) {
    }

    /** weekday: 1 = dushanba ... 7 = yakshanba; hour: 0-23. */
    public record HeatCell(int weekday, int hour, long visits) {
    }
}
