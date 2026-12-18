package uz.klinika.payroll;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import uz.klinika.security.CurrentUser;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/** Admin: /api/admin/payroll. Shifokor: /api/doctor/earnings. */
@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class PayrollController {

    private final PayrollService payrollService;

    @GetMapping("/admin/payroll")
    public PayrollReport report(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return payrollService.report(from, to);
    }

    @PutMapping("/admin/payroll/doctors/{doctorId}/commission")
    public void setCommission(@PathVariable Long doctorId, @Valid @RequestBody CommissionRequest req) {
        payrollService.setCommission(doctorId, req.percent());
    }

    @GetMapping("/admin/payroll/services")
    public List<PayrollService.ServiceRate> serviceRates() {
        return payrollService.serviceRates();
    }

    /** percent bo'sh yuborilsa, xizmatning alohida foizi olib tashlanadi. */
    @PutMapping("/admin/payroll/services/{serviceId}/commission")
    public void setServiceCommission(@PathVariable Long serviceId, @Valid @RequestBody ServiceCommissionRequest req) {
        payrollService.setServiceCommission(serviceId, req.percent());
    }

    @GetMapping("/admin/payroll/export")
    public ResponseEntity<byte[]> export(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        PayrollReport r = payrollService.report(from, to);
        List<List<Object>> rows = new ArrayList<>();
        for (PayrollReport.Row row : r.rows()) {
            rows.add(List.of(row.doctorName(), row.specialty(), row.completedVisits(), row.revenue(),
                    row.commissionPercent(), row.salary()));
        }
        long visits = r.rows().stream().mapToLong(PayrollReport.Row::completedVisits).sum();
        java.math.BigDecimal revenue = r.rows().stream().map(PayrollReport.Row::revenue).reduce(java.math.BigDecimal.ZERO, java.math.BigDecimal::add);
        java.math.BigDecimal salary = r.rows().stream().map(PayrollReport.Row::salary).reduce(java.math.BigDecimal.ZERO, java.math.BigDecimal::add);
        return uz.klinika.common.Xlsx.of(uz.klinika.common.I18n.tr("BaxaMed: ish haqi"), uz.klinika.common.Xlsx.subtitle(r.from(), r.to()))
                .table(null, uz.klinika.common.Xlsx.tr(List.of("Shifokor", "Mutaxassislik", "Tugagan qabullar", "Tushum (so'm)",
                                "Asosiy foiz (%)", "Ish haqi (so'm)")), rows,
                        java.util.Arrays.asList(uz.klinika.common.I18n.tr("Jami"), "", visits, revenue, "", salary))
                .response("ish-haqi-" + r.from() + "_" + r.to() + ".xlsx");
    }

    @GetMapping("/doctor/earnings")
    public EarningsReport earnings(
            @AuthenticationPrincipal CurrentUser current,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return payrollService.earnings(current.id(), from, to);
    }
}
