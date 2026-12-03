package uz.klinika.report;

import uz.klinika.common.World;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.sql.Date;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Admin hisobotlari. Hisob-kitoblar bazada (SQL) bajariladi: ma'lumot ko'p bo'lsa ham ilova xotirasiga yuklanmaydi.
 * Pul "to'langan" deb to'lov qabul qilingan kunga qarab, qabul/xizmat/bemor esa qabul vaqtiga qarab hisoblanadi.
 */
@Service
@RequiredArgsConstructor
public class ReportService {

    private static final BigDecimal ZERO = BigDecimal.ZERO.setScale(2);

    private final JdbcTemplate jdbc;
    private final World world;
    private final Clock clock;

    @Transactional(readOnly = true)
    public ReportSummary summary(LocalDate fromDate, LocalDate toDate) {
        world.enterReports();
        Period period = Period.of(fromDate, toDate, clock);
        LocalDateTime from = period.fromAt();
        LocalDateTime to = period.toAt();
        LocalDateTime now = LocalDateTime.now(clock);

        BigDecimal revenue = money("SELECT COALESCE(SUM(amount), 0) FROM payments WHERE paid_at >= ? AND paid_at < ?", from, to);

        // Qabul vaqti shu davrda bo'lgan, bekor qilinmagan hisoblar
        Map<String, Object> billing = jdbc.queryForMap("""
                SELECT COALESCE(SUM(i.amount - i.discount), 0) AS billed, COALESCE(SUM(i.discount), 0) AS discounts
                FROM invoices i JOIN appointments a ON a.id = i.appointment_id
                WHERE i.status <> 'CANCELLED' AND a.start_at >= ? AND a.start_at < ?
                """, from, to);

        BigDecimal debt = money("""
                SELECT COALESCE(SUM(amount - discount - paid), 0) FROM invoices
                WHERE status IN ('UNPAID', 'PARTIAL')
                """);

        Map<String, BigDecimal> byMethod = new LinkedHashMap<>();
        for (String m : List.of("CASH", "CARD", "TRANSFER")) byMethod.put(m, ZERO);
        jdbc.query("SELECT method, SUM(amount) AS total FROM payments WHERE paid_at >= ? AND paid_at < ? GROUP BY method",
                rs -> {
                    byMethod.put(rs.getString("method"), rs.getBigDecimal("total"));
                }, from, to);

        // Qabullar holati. "upcoming": hali bo'lmagan faol qabullar
        Map<String, Object> st = jdbc.queryForMap("""
                SELECT COUNT(*) FILTER (WHERE status <> 'CANCELLED') AS total,
                       COUNT(*) FILTER (WHERE status = 'COMPLETED') AS completed,
                       COUNT(*) FILTER (WHERE status = 'NO_SHOW') AS no_show,
                       COUNT(*) FILTER (WHERE status = 'CANCELLED') AS cancelled,
                       COUNT(*) FILTER (WHERE status IN ('PENDING', 'CONFIRMED') AND start_at > ?) AS upcoming
                FROM appointments WHERE start_at >= ? AND start_at < ?
                """, now, from, to);
        long completed = num(st.get("completed"));
        long noShow = num(st.get("no_show"));
        double noShowPercent = completed + noShow == 0 ? 0 : Math.round(noShow * 1000.0 / (completed + noShow)) / 10.0;
        var appointments = new ReportSummary.Appointments(num(st.get("total")), completed, noShow,
                num(st.get("cancelled")), num(st.get("upcoming")), noShowPercent);

        // Bemor = akkaunt egasi yoki oila a'zosi (alohida odam). Yangi: klinikaga birinchi qabuli shu davrda
        Map<String, Object> pt = jdbc.queryForMap("""
                WITH person AS (
                    SELECT patient_id, COALESCE(family_member_id, 0) AS m, MIN(start_at) AS first_at
                    FROM appointments WHERE status <> 'CANCELLED' GROUP BY patient_id, COALESCE(family_member_id, 0)
                ), active AS (
                    SELECT DISTINCT patient_id, COALESCE(family_member_id, 0) AS m
                    FROM appointments WHERE status <> 'CANCELLED' AND start_at >= ? AND start_at < ?
                )
                SELECT COUNT(*) AS active_count,
                       COUNT(*) FILTER (WHERE p.first_at >= ?) AS new_count
                FROM active a JOIN person p ON p.patient_id = a.patient_id AND p.m = a.m
                """, from, to, from);
        long active = num(pt.get("active_count"));
        long fresh = num(pt.get("new_count"));
        var patients = new ReportSummary.Patients(active, fresh, active - fresh);

        return new ReportSummary(period.from(), period.to(), revenue, (BigDecimal) billing.get("billed"),
                (BigDecimal) billing.get("discounts"), debt, byMethod, appointments, patients,
                daily(period), doctors(period), services(period));
    }

    /** Kunlar bo'yicha tushum; to'lov bo'lmagan kunlar 0 bilan to'ldiriladi (grafik uzluksiz bo'lsin). */
    @Transactional(readOnly = true)
    public List<ReportSummary.DayRevenue> daily(Period period) {
        world.enterReports();
        Map<LocalDate, BigDecimal> byDay = new LinkedHashMap<>();
        for (LocalDate d = period.from(); !d.isAfter(period.to()); d = d.plusDays(1)) byDay.put(d, ZERO);
        jdbc.query("""
                SELECT CAST(paid_at AS date) AS day, SUM(amount) AS total FROM payments
                WHERE paid_at >= ? AND paid_at < ? GROUP BY CAST(paid_at AS date)
                """, rs -> {
            Date day = rs.getDate("day");
            byDay.put(day.toLocalDate(), rs.getBigDecimal("total"));
        }, period.fromAt(), period.toAt());
        List<ReportSummary.DayRevenue> out = new ArrayList<>();
        byDay.forEach((d, v) -> out.add(new ReportSummary.DayRevenue(d, v)));
        return out;
    }

    @Transactional(readOnly = true)
    public List<ReportSummary.DoctorRow> doctors(Period period) {
        world.enterReports();
        // Har shifokor uchun alohida ichki so'rov o'rniga: qabullar va to'lovlar bir martadan guruhlanadi
        return jdbc.query("""
                WITH a AS (
                    SELECT doctor_id,
                           COUNT(*) FILTER (WHERE status <> 'CANCELLED') AS total,
                           COUNT(*) FILTER (WHERE status = 'COMPLETED') AS completed,
                           COUNT(*) FILTER (WHERE status = 'NO_SHOW') AS no_show
                    FROM appointments WHERE start_at >= ? AND start_at < ? GROUP BY doctor_id
                ), pay AS (
                    SELECT i.doctor_id, SUM(p.amount) AS revenue
                    FROM payments p JOIN invoices i ON i.id = p.invoice_id
                    WHERE p.paid_at >= ? AND p.paid_at < ? GROUP BY i.doctor_id
                )
                SELECT d.id, u.full_name, s.name AS specialty, COALESCE(a.total, 0) AS total,
                       COALESCE(a.completed, 0) AS completed, COALESCE(a.no_show, 0) AS no_show,
                       COALESCE(pay.revenue, 0) AS revenue
                FROM doctors d JOIN users u ON u.id = d.user_id JOIN specialties s ON s.id = d.specialty_id
                LEFT JOIN a ON a.doctor_id = d.id
                LEFT JOIN pay ON pay.doctor_id = d.id
                ORDER BY revenue DESC, u.full_name
                """, (rs, i) -> new ReportSummary.DoctorRow(rs.getLong("id"), rs.getString("full_name"),
                rs.getString("specialty"), rs.getLong("total"), rs.getLong("completed"), rs.getLong("no_show"),
                rs.getBigDecimal("revenue")),
                period.fromAt(), period.toAt(), period.fromAt(), period.toAt());
    }

    @Transactional(readOnly = true)
    public List<ReportSummary.ServiceRow> services(Period period) {
        world.enterReports();
        return jdbc.query("""
                SELECT COALESCE(a.service_name, 'Qabul') AS name, COUNT(*) AS cnt,
                       COALESCE(SUM(i.amount - i.discount) FILTER (WHERE i.status <> 'CANCELLED'), 0) AS billed
                FROM appointments a LEFT JOIN invoices i ON i.appointment_id = a.id
                WHERE a.status <> 'CANCELLED' AND a.start_at >= ? AND a.start_at < ?
                GROUP BY COALESCE(a.service_name, 'Qabul')
                ORDER BY cnt DESC, billed DESC LIMIT 10
                """, (rs, i) -> new ReportSummary.ServiceRow(rs.getString("name"), rs.getLong("cnt"),
                rs.getBigDecimal("billed")), period.fromAt(), period.toAt());
    }

    /** CSV uchun: davrdagi barcha to'lovlar (eng ko'pi bilan 5000 ta). */
    @Transactional(readOnly = true)
    public List<List<Object>> paymentRows(Period period) {
        world.enterReports();
        return jdbc.query("""
                SELECT p.paid_at, COALESCE(fm.full_name, pu.full_name) AS person, i.description, p.amount, p.method,
                       p.received_by_name, du.full_name AS doctor
                FROM payments p
                JOIN invoices i ON i.id = p.invoice_id
                JOIN appointments a ON a.id = i.appointment_id
                JOIN users pu ON pu.id = i.patient_id
                LEFT JOIN family_members fm ON fm.id = a.family_member_id
                JOIN doctors d ON d.id = i.doctor_id JOIN users du ON du.id = d.user_id
                WHERE p.paid_at >= ? AND p.paid_at < ?
                ORDER BY p.paid_at LIMIT 5000
                """, (rs, n) -> {
            List<Object> row = new ArrayList<>();
            row.add(rs.getTimestamp("paid_at").toLocalDateTime().toString().replace('T', ' '));
            row.add(rs.getString("person"));
            row.add(rs.getString("doctor"));
            row.add(rs.getString("description"));
            row.add(rs.getBigDecimal("amount"));
            row.add(rs.getString("method"));
            row.add(rs.getString("received_by_name"));
            return row;
        }, period.fromAt(), period.toAt());
    }

    private BigDecimal money(String sql, Object... args) {
        BigDecimal v = jdbc.queryForObject(sql, BigDecimal.class, args);
        return v == null ? ZERO : v;
    }

    private static long num(Object o) {
        return o == null ? 0 : ((Number) o).longValue();
    }
}
