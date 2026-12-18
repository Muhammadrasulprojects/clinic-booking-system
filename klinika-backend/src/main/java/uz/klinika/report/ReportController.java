package uz.klinika.report;

import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import uz.klinika.common.BadRequestException;
import uz.klinika.common.Xlsx;
import uz.klinika.common.I18n;
import uz.klinika.notification.NotificationTexts;

import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** /api/admin/** faqat ADMIN uchun (SecurityConfig). */
@RestController
@RequestMapping("/api/admin/reports")
@RequiredArgsConstructor
public class ReportController {

    private final ReportService reportService;
    private final ManagementReportService managementReportService;
    private final Clock clock;

    @GetMapping
    public ReportSummary summary(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return reportService.summary(from, to);
    }

    /** Rahbar hisoboti: o'tgan davr bilan taqqoslash, 12 oylik trend, bo'limlar, marketing, CRM, xulosalar. */
    @GetMapping("/management")
    public ManagementReport management(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return managementReportService.build(from, to);
    }

    /** Rahbar hisoboti Excel'da (16.12: chiroyli .xlsx): asosiy ko'rsatkichlar, shifokorlar kesimi va oylar — bitta faylda. */
    @GetMapping("/management/export")
    public ResponseEntity<byte[]> managementExport(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        ManagementReport r = managementReportService.build(from, to);
        List<List<Object>> kpis = new ArrayList<>();
        for (ManagementReport.Kpi k : r.kpis()) {
            kpis.add(Arrays.asList(k.label(), k.value(), k.previous(), k.changePercent()));
        }
        List<List<Object>> doctors = new ArrayList<>();
        for (ManagementReport.DoctorRow d : r.doctors()) {
            doctors.add(Arrays.asList(d.name(), NotificationTexts.specialty(d.specialty(), I18n.lang()), d.visits(), d.completed(),
                    d.revenue(), d.averageCheck(), d.noShowPercent(), d.returningPercent()));
        }
        List<List<Object>> months = new ArrayList<>();
        for (ManagementReport.MonthRow m : r.months()) {
            months.add(Arrays.asList(m.month().toString().substring(0, 7), m.revenue(), m.visits(), m.newPatients()));
        }
        return Xlsx.of(I18n.tr("BaxaMed: rahbar hisoboti"), Xlsx.subtitle(r.from(), r.to()))
                .table(I18n.tr("Asosiy ko'rsatkichlar"), Xlsx.tr(List.of("Ko'rsatkich", "Shu davr", "O'tgan davr", "O'zgarish %")), kpis, null)
                .table(I18n.tr("Shifokorlar"), Xlsx.tr(List.of("Shifokor", "Mutaxassislik", "Qabullar", "O'tkazilgan", "Tushum (so'm)",
                        "O'rtacha chek", "Kelmaganlar %", "Qaytganlar %")), doctors, null)
                .table(I18n.tr("Oylar bo'yicha"), Xlsx.tr(List.of("Oy", "Kassa tushumi (so'm)", "Qabullar", "Yangi bemorlar")), months, null)
                .response("rahbar-hisoboti-" + r.from() + "_" + r.to() + ".xlsx");
    }

    /** type: daily | doctors | services | payments. 16.12: Excel (.xlsx) — sarlavha, davr, "Jami" qatori bilan. */
    @GetMapping("/export")
    public ResponseEntity<byte[]> export(
            @RequestParam String type,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        Period period = Period.of(from, to, clock);
        String name = "hisobot-" + type + "-" + period.from() + "_" + period.to() + ".xlsx";
        String subtitle = Xlsx.subtitle(period.from(), period.to());
        List<List<Object>> rows = new ArrayList<>();
        switch (type) {
            case "daily" -> {
                java.math.BigDecimal total = java.math.BigDecimal.ZERO;
                for (var d : reportService.daily(period)) {
                    rows.add(Arrays.asList(d.date().format(java.time.format.DateTimeFormatter.ofPattern("dd.MM.yyyy")), d.amount()));
                    total = total.add(d.amount());
                }
                return Xlsx.of(I18n.tr("BaxaMed: kunlik tushum"), subtitle)
                        .table(null, Xlsx.tr(List.of("Sana", "Tushum (so'm)")), rows, Arrays.asList(I18n.tr("Jami"), total))
                        .response(name);
            }
            case "doctors" -> {
                long visits = 0, completed = 0, noShow = 0;
                java.math.BigDecimal revenue = java.math.BigDecimal.ZERO;
                for (var d : reportService.doctors(period)) {
                    rows.add(Arrays.asList(d.doctorName(), d.specialty(), d.appointments(), d.completed(), d.noShow(), d.revenue()));
                    visits += d.appointments();
                    completed += d.completed();
                    noShow += d.noShow();
                    revenue = revenue.add(d.revenue());
                }
                return Xlsx.of(I18n.tr("BaxaMed: shifokorlar"), subtitle)
                        .table(null, Xlsx.tr(List.of("Shifokor", "Mutaxassislik", "Qabullar", "Tugagan", "Kelmagan", "Tushum (so'm)")),
                                rows, Arrays.asList(I18n.tr("Jami"), "", visits, completed, noShow, revenue))
                        .response(name);
            }
            case "services" -> {
                long count = 0;
                java.math.BigDecimal billed = java.math.BigDecimal.ZERO;
                for (var x : reportService.services(period)) {
                    rows.add(Arrays.asList(x.name(), x.count(), x.billed()));
                    count += x.count();
                    billed = billed.add(x.billed());
                }
                return Xlsx.of(I18n.tr("BaxaMed: xizmatlar"), subtitle)
                        .table(null, Xlsx.tr(List.of("Xizmat", "Qabullar soni", "Hisob summasi (so'm)")), rows,
                                Arrays.asList(I18n.tr("Jami"), count, billed))
                        .response(name);
            }
            case "payments" -> {
                List<List<Object>> payments = reportService.paymentRows(period);
                for (List<Object> row : payments) {
                    // "2026-12-17 10:40:00" -> "17.12.2026 10:40", "CASH" -> "Naqd"
                    String at = String.valueOf(row.get(0));
                    if (at.length() >= 16) row.set(0, at.substring(8, 10) + "." + at.substring(5, 7) + "." + at.substring(0, 4) + " " + at.substring(11, 16));
                    row.set(5, switch (String.valueOf(row.get(5))) {
                        case "CASH" -> I18n.tr("Naqd");
                        case "CARD" -> I18n.tr("Karta");
                        case "TRANSFER" -> I18n.tr("O'tkazma");
                        default -> row.get(5);
                    });
                }
                java.math.BigDecimal total = payments.stream().map(p -> p.size() > 4 && p.get(4) instanceof java.math.BigDecimal b
                        ? b : java.math.BigDecimal.ZERO).reduce(java.math.BigDecimal.ZERO, java.math.BigDecimal::add);
                return Xlsx.of(I18n.tr("BaxaMed: to'lovlar"), subtitle)
                        .table(null, Xlsx.tr(List.of("Vaqt", "Bemor", "Shifokor", "Xizmat", "Summa (so'm)", "Turi", "Kassir")),
                                payments, Arrays.asList(I18n.tr("Jami"), "", "", "", total, "", ""))
                        .response(name);
            }
            default -> throw new BadRequestException("Noma'lum hisobot turi: " + type);
        }
    }
}
