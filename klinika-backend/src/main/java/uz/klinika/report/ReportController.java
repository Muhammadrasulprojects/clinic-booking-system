package uz.klinika.report;

import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import uz.klinika.common.BadRequestException;

import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/** /api/admin/** faqat ADMIN uchun (SecurityConfig). */
@RestController
@RequestMapping("/api/admin/reports")
@RequiredArgsConstructor
public class ReportController {

    private final ReportService reportService;
    private final Clock clock;

    @GetMapping
    public ReportSummary summary(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return reportService.summary(from, to);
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
}
