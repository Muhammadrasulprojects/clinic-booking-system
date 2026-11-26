package uz.klinika.report;

import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import uz.klinika.common.BadRequestException;
import uz.klinika.common.Csv;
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

    /** Rahbar hisoboti Excel uchun: shifokorlar kesimi va asosiy ko'rsatkichlar bitta faylda. */
    @GetMapping("/management/export")
    public ResponseEntity<byte[]> managementExport(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        ManagementReport r = managementReportService.build(from, to);
        List<List<Object>> rows = new ArrayList<>();
        rows.add(trRow(List.of("Ko'rsatkich", "Shu davr", "O'tgan davr", "O'zgarish %", "", "", "", "")));
        for (ManagementReport.Kpi k : r.kpis()) {
            rows.add(Arrays.asList(k.label(), k.value(), k.previous(), k.changePercent(), "", "", "", ""));
        }
        rows.add(List.of("", "", "", "", "", "", "", ""));
        rows.add(trRow(List.of("Shifokor", "Mutaxassislik", "Qabullar", "O'tkazilgan", "Tushum (so'm)",
                "O'rtacha chek", "Kelmaganlar %", "Qaytganlar %")));
        for (ManagementReport.DoctorRow d : r.doctors()) {
            rows.add(Arrays.asList(d.name(), NotificationTexts.specialty(d.specialty(), I18n.lang()), d.visits(), d.completed(),
                    d.revenue(), d.averageCheck(), d.noShowPercent(), d.returningPercent()));
        }
        rows.add(List.of("", "", "", "", "", "", "", ""));
        rows.add(trRow(List.of("Oy", "Kassa tushumi (so'm)", "Qabullar", "Yangi bemorlar", "", "", "", "")));
        for (ManagementReport.MonthRow m : r.months()) {
            rows.add(List.of(m.month().toString().substring(0, 7), m.revenue(), m.visits(), m.newPatients(), "", "", "", ""));
        }
        String name = "rahbar-hisoboti-" + r.from() + "_" + r.to() + ".csv";
        return Csv.response(name, List.of("BaxaMed: rahbar hisoboti " + r.from() + " - " + r.to(), "", "", "", "", "", "", ""), rows);
    }

    /** type: daily | doctors | services | payments. Excel'da ochiladigan CSV. */
    @GetMapping("/export")
    public ResponseEntity<byte[]> export(
            @RequestParam String type,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        Period period = Period.of(from, to, clock);
        String name = "hisobot-" + type + "-" + period.from() + "_" + period.to() + ".csv";
        List<List<Object>> rows = new ArrayList<>();
        switch (type) {
            case "daily" -> {
                reportService.daily(period).forEach(d -> rows.add(List.of(d.date().toString(), d.amount())));
                return Csv.response(name, List.of("Sana", "Tushum (so'm)"), rows);
            }
            case "doctors" -> {
                reportService.doctors(period).forEach(d -> rows.add(List.of(d.doctorName(), d.specialty(),
                        d.appointments(), d.completed(), d.noShow(), d.revenue())));
                return Csv.response(name, List.of("Shifokor", "Mutaxassislik", "Qabullar", "Tugagan", "Kelmagan",
                        "Tushum (so'm)"), rows);
            }
            case "services" -> {
                reportService.services(period).forEach(s -> rows.add(List.of(s.name(), s.count(), s.billed())));
                return Csv.response(name, List.of("Xizmat", "Qabullar soni", "Hisob summasi (so'm)"), rows);
            }
            case "payments" -> {
                return Csv.response(name, List.of("Vaqt", "Bemor", "Shifokor", "Xizmat", "Summa (so'm)", "Turi",
                        "Kassir"), reportService.paymentRows(period));
            }
            default -> throw new BadRequestException("Noma'lum hisobot turi: " + type);
        }
    }

    private static List<Object> trRow(List<String> cells) {
        return cells.stream().map(c -> (Object) I18n.tr(c)).toList();
    }
}
