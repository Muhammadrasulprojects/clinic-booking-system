package uz.klinika.payroll;

import uz.klinika.common.World;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import uz.klinika.audit.AuditAction;
import uz.klinika.audit.AuditService;
import uz.klinika.catalog.MedicalService;
import uz.klinika.catalog.MedicalServiceRepository;
import uz.klinika.common.NotFoundException;
import uz.klinika.doctor.Doctor;
import uz.klinika.doctor.DoctorRepository;
import uz.klinika.report.Period;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * Ish haqi = davrda qabul qilingan to'lovlar yig'indisi x shifokor foizi.
 * Pul qabul qilingan kunga qarab hisoblanadi (qarz bo'lib qolgan qabul uchun ish haqi to'lov kelganda hisoblanadi).
 * Chegirma allaqachon hisob summasida hisobga olingan.
 */
@Service
@RequiredArgsConstructor
public class PayrollService {

    private final JdbcTemplate jdbc;
    private final World world;
    private final DoctorRepository doctorRepository;
    private final MedicalServiceRepository serviceRepository;
    private final AuditService auditService;
    private final Clock clock;

    @Transactional(readOnly = true)
    public PayrollReport report(LocalDate fromDate, LocalDate toDate) {
        world.enterReports();
        Period period = Period.of(fromDate, toDate, clock);
        List<PayrollReport.Row> rows = jdbc.query("""
                SELECT d.id, u.full_name, s.name AS specialty, d.active, d.commission_percent,
                  (SELECT COUNT(*) FROM appointments a WHERE a.doctor_id = d.id AND a.status = 'COMPLETED'
                      AND a.start_at >= ? AND a.start_at < ?) AS visits,
                  (SELECT COALESCE(SUM(p.amount), 0) FROM payments p JOIN invoices i ON i.id = p.invoice_id
                      WHERE i.doctor_id = d.id AND p.paid_at >= ? AND p.paid_at < ?) AS revenue,
                  (SELECT COALESCE(SUM(p.amount * COALESCE(sv.commission_percent, d.commission_percent) / 100), 0)
                      FROM payments p JOIN invoices i ON i.id = p.invoice_id
                      JOIN appointments ap ON ap.id = i.appointment_id
                      LEFT JOIN services sv ON sv.id = ap.service_id
                      WHERE i.doctor_id = d.id AND p.paid_at >= ? AND p.paid_at < ?) AS salary
                FROM doctors d JOIN users u ON u.id = d.user_id JOIN specialties s ON s.id = d.specialty_id
                ORDER BY u.full_name
                """, (rs, n) -> {
            BigDecimal revenue = rs.getBigDecimal("revenue");
            BigDecimal percent = rs.getBigDecimal("commission_percent");
            return new PayrollReport.Row(rs.getLong("id"), rs.getString("full_name"), rs.getString("specialty"),
                    rs.getBoolean("active"), rs.getLong("visits"), revenue, percent,
                    rs.getBigDecimal("salary").setScale(2, RoundingMode.HALF_UP));
        }, period.fromAt(), period.toAt(), period.fromAt(), period.toAt(), period.fromAt(), period.toAt());

        // Ishdan ketgan shifokor shu davrda pul olmagan bo'lsa, ro'yxatni to'ldirib turmaydi
        List<PayrollReport.Row> shown = rows.stream()
                .filter(r -> r.active() || r.revenue().signum() > 0).toList();
        BigDecimal totalRevenue = shown.stream().map(PayrollReport.Row::revenue).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal totalSalary = shown.stream().map(PayrollReport.Row::salary).reduce(BigDecimal.ZERO, BigDecimal::add);
        return new PayrollReport(period.from(), period.to(), totalRevenue, totalSalary, shown);
    }

    @Transactional
    public void setCommission(Long doctorId, BigDecimal percent) {
        Doctor doctor = doctorRepository.findById(doctorId)
                .orElseThrow(() -> new NotFoundException("Shifokor topilmadi"));
        BigDecimal old = doctor.getCommissionPercent();
        doctor.setCommissionPercent(percent.setScale(2, RoundingMode.HALF_UP));
        auditService.log(AuditAction.COMMISSION_CHANGED, "doctor", doctorId, old + " -> " + doctor.getCommissionPercent());
    }

    /** Xizmatlar va ularning alohida foizlari (bo'sh = shifokorning umumiy foizi). */
    @Transactional(readOnly = true)
    public List<ServiceRate> serviceRates() {
        return jdbc.query("""
                SELECT sv.id, sv.name, sv.price, sv.active, sv.commission_percent, u.full_name, d.commission_percent AS base
                FROM services sv JOIN doctors d ON d.id = sv.doctor_id JOIN users u ON u.id = d.user_id
                ORDER BY u.full_name, sv.name
                """, (rs, n) -> new ServiceRate(rs.getLong("id"), rs.getString("name"), rs.getString("full_name"),
                rs.getBigDecimal("price"), rs.getBoolean("active"), rs.getBigDecimal("commission_percent"),
                rs.getBigDecimal("base")));
    }

    /** percent == null: xizmatning alohida foizi olib tashlanadi. */
    @Transactional
    public void setServiceCommission(Long serviceId, BigDecimal percent) {
        MedicalService service = serviceRepository.findById(serviceId)
                .orElseThrow(() -> new NotFoundException("Xizmat topilmadi"));
        BigDecimal old = service.getCommissionPercent();
        service.setCommissionPercent(percent == null ? null : percent.setScale(2, RoundingMode.HALF_UP));
        auditService.log(AuditAction.SERVICE_COMMISSION_CHANGED, "service", serviceId,
                service.getName() + ": " + old + " -> " + service.getCommissionPercent());
    }

    public record ServiceRate(Long id, String name, String doctorName, BigDecimal price, boolean active,
                              BigDecimal commissionPercent, BigDecimal doctorPercent) {
    }

    @Transactional(readOnly = true)
    public EarningsReport earnings(Long doctorUserId, LocalDate fromDate, LocalDate toDate) {
        world.enterReports();
        Doctor doctor = doctorRepository.findByUserId(doctorUserId)
                .orElseThrow(() -> new NotFoundException("Shifokor profili topilmadi"));
        Period period = Period.of(fromDate, toDate, clock);
        BigDecimal percent = doctor.getCommissionPercent();

        Long visits = jdbc.queryForObject("""
                SELECT COUNT(*) FROM appointments
                WHERE doctor_id = ? AND status = 'COMPLETED' AND start_at >= ? AND start_at < ?
                """, Long.class, doctor.getId(), period.fromAt(), period.toAt());

        List<EarningsReport.Day> days = new ArrayList<>();
        BigDecimal[] total = {BigDecimal.ZERO};
        BigDecimal[] totalSalary = {BigDecimal.ZERO};
        jdbc.query("""
                SELECT CAST(p.paid_at AS date) AS day, SUM(p.amount) AS revenue,
                       SUM(p.amount * COALESCE(sv.commission_percent, ?) / 100) AS salary
                FROM payments p JOIN invoices i ON i.id = p.invoice_id
                JOIN appointments ap ON ap.id = i.appointment_id
                LEFT JOIN services sv ON sv.id = ap.service_id
                WHERE i.doctor_id = ? AND p.paid_at >= ? AND p.paid_at < ?
                GROUP BY CAST(p.paid_at AS date) ORDER BY day
                """, rs -> {
            BigDecimal revenue = rs.getBigDecimal("revenue");
            BigDecimal salary = rs.getBigDecimal("salary").setScale(2, RoundingMode.HALF_UP);
            total[0] = total[0].add(revenue);
            totalSalary[0] = totalSalary[0].add(salary);
            days.add(new EarningsReport.Day(rs.getDate("day").toLocalDate(), revenue, salary));
        }, percent, doctor.getId(), period.fromAt(), period.toAt());

        return new EarningsReport(period.from(), period.to(), percent, visits == null ? 0 : visits, total[0],
                totalSalary[0], days);
    }

    static BigDecimal share(BigDecimal revenue, BigDecimal percent) {
        return revenue.multiply(percent).divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);
    }
}
