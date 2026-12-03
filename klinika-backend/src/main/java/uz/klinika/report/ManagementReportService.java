package uz.klinika.report;

import uz.klinika.common.World;
import com.fasterxml.jackson.core.type.TypeReference;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import uz.klinika.cache.JsonCache;
import uz.klinika.common.I18n;

import static uz.klinika.common.I18n.pick;

/**
 * Rahbar hisoboti. Hamma hisob PostgreSQL'da (GROUP BY, FILTER, CTE): qabul va to'lovlar Java'ga yuklanmaydi,
 * shuning uchun ma'lumot yuz minglab qatorga yetsa ham bir necha o'nlab so'rov bilan tez ishlaydi.
 *
 * Atamalar:
 * - "Kassa tushumi" = haqiqiy pul: naqd/karta/o'tkazma to'lovlari, qaytarishlar ayrilgan.
 * - "Xizmatlar tushumi" (shifokor kesimida) = shu shifokor xizmatlari uchun to'lovlar, paket hisobidan
 *   yopilganlari ham (xizmat qiymati sifatida).
 */
@Service
@RequiredArgsConstructor
public class ManagementReportService {

    /** Hisobot bir necha o'nlab yig'ma so'rov: qayta ochilganda bazani band qilmaslik uchun qisqa muddat keshlanadi. */
    private static final Duration CACHE_TTL = Duration.ofMinutes(2);

    private final ReportMetrics metrics;
    private final World world;
    private final Clock clock;
    private final JsonCache cache;

    @org.springframework.transaction.annotation.Transactional(readOnly = true)
    public ManagementReport build(LocalDate fromDate, LocalDate toDate) {
        world.enterReports();
        Period period = Period.of(fromDate, toDate, clock);
        String lang = I18n.lang();
        return cache.get("report:management:" + lang + ":" + period.from() + ":" + period.to(),
                new TypeReference<ManagementReport>() {
                }, CACHE_TTL, () -> compute(period, lang));
    }

    /** lang: ko'rsatkich nomlari va xulosalar tili (uz/ru/en). */
    ManagementReport compute(Period period, String l) {
        long days = ChronoUnit.DAYS.between(period.from(), period.to()) + 1;
        LocalDate prevTo = period.from().minusDays(1);
        LocalDate prevFrom = prevTo.minusDays(days - 1);
        Period prev = new Period(prevFrom, prevTo);

        ReportMetrics.Core now = metrics.core(period);
        ReportMetrics.Core before = metrics.core(prev);
        BigDecimal debt = metrics.currentDebt();

        List<ManagementReport.Kpi> kpis = List.of(
                kpi("cashIn", pick(l, "Kassa tushumi", "Кассовая выручка", "Cash revenue"), now.cashIn(), before.cashIn(), "so'm", true),
                kpi("visits", pick(l, "O'tkazilgan qabullar", "Проведённые приёмы", "Completed appointments"), now.visits(), before.visits(), "ta", true),
                kpi("newPatients", pick(l, "Yangi bemorlar", "Новые пациенты", "New patients"), now.newPatients(), before.newPatients(), "kishi", true),
                kpi("averageCheck", pick(l, "O'rtacha chek", "Средний чек", "Average bill"), now.averageCheck(), before.averageCheck(), "so'm", true),
                kpi("returning", pick(l, "Qaytib kelganlar ulushi", "Доля вернувшихся", "Returning patients"), now.returningPercent(), before.returningPercent(), "%", true),
                kpi("noShow", pick(l, "Kelmaganlar ulushi", "Доля неявок", "No-show rate"), now.noShowPercent(), before.noShowPercent(), "%", false),
                kpi("cancelled", pick(l, "Bekor qilinganlar ulushi", "Доля отмен", "Cancellation rate"), now.cancelPercent(), before.cancelPercent(), "%", false),
                kpi("rating", pick(l, "O'rtacha baho", "Средняя оценка", "Average rating"), now.rating(), before.rating(), "/ 5", true),
                new ManagementReport.Kpi("debt", pick(l, "Bemorlar qarzi (hozir)", "Долги пациентов (сейчас)", "Patient debt (now)"), debt, null, null, "so'm", false));

        List<ManagementReport.DoctorRow> doctors = metrics.doctors(period);
        List<ManagementReport.HeatCell> heatmap = metrics.heatmap(period);
        ManagementReport.Money money = metrics.money(period, debt);
        ManagementReport.Marketing marketing = metrics.marketing(period);
        ManagementReport.Crm crm = metrics.crm(period);

        return new ManagementReport(period.from(), period.to(), prevFrom, prevTo, kpis,
                ReportInsights.insights(now, before, debt, doctors, heatmap, money, marketing, crm, l),
                metrics.months(period.to()), doctors, money, marketing, crm, heatmap);
    }

    // ---------------- yordamchi ----------------

    private static ManagementReport.Kpi kpi(String key, String label, BigDecimal value, BigDecimal previous, String unit,
                                            boolean goodWhenUp) {
        return new ManagementReport.Kpi(key, label, value, previous, ReportInsights.change(value, previous), unit, goodWhenUp);
    }
}
