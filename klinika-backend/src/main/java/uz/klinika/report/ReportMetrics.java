package uz.klinika.report;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Rahbar hisobotining SQL qismi: har bir bo'lim bitta-ikkita yig'ma so'rov (GROUP BY, FILTER, CTE).
 * Qabul va to'lovlar Java'ga yuklanmaydi. Atamalar {@link ManagementReportService} izohida.
 */
@Component
@RequiredArgsConstructor
class ReportMetrics {

    static final BigDecimal ZERO = BigDecimal.ZERO.setScale(2);

    private final JdbcTemplate jdbc;

    BigDecimal currentDebt() {
        return money("SELECT COALESCE(SUM(amount - discount - paid), 0) FROM invoices WHERE status IN ('UNPAID', 'PARTIAL')");
    }

    // ---------------- asosiy ko'rsatkichlar ----------------

    record Core(BigDecimal cashIn, BigDecimal visits, BigDecimal newPatients, BigDecimal averageCheck,
                        BigDecimal returningPercent, BigDecimal noShowPercent, BigDecimal cancelPercent,
                        BigDecimal rating) {
    }

    Core core(Period p) {
        LocalDateTime from = p.fromAt();
        LocalDateTime to = p.toAt();
        BigDecimal cashIn = money("""
                SELECT (SELECT COALESCE(SUM(amount), 0) FROM payments
                         WHERE method <> 'PACKAGE' AND paid_at >= ? AND paid_at < ?)
                     + (SELECT COALESCE(SUM(amount), 0) FROM package_payments WHERE paid_at >= ? AND paid_at < ?)
                """, from, to, from, to);

        Map<String, Object> st = jdbc.queryForMap("""
                SELECT COUNT(*) AS total,
                       COUNT(*) FILTER (WHERE status = 'COMPLETED') AS completed,
                       COUNT(*) FILTER (WHERE status = 'NO_SHOW') AS no_show,
                       COUNT(*) FILTER (WHERE status = 'CANCELLED') AS cancelled
                FROM appointments WHERE start_at >= ? AND start_at < ?
                """, from, to);
        long total = num(st.get("total"));
        long completed = num(st.get("completed"));
        long noShow = num(st.get("no_show"));
        long cancelled = num(st.get("cancelled"));

        // Bemor = akkaunt egasi yoki oila a'zosi. Yangi: birinchi o'tkazilgan qabuli shu davrda.
        Map<String, Object> pt = jdbc.queryForMap("""
                WITH visited AS (
                    SELECT DISTINCT patient_id, COALESCE(family_member_id, 0) AS m
                    FROM appointments WHERE status = 'COMPLETED' AND start_at >= ? AND start_at < ?
                )
                SELECT COUNT(*) AS persons,
                       COUNT(*) FILTER (WHERE EXISTS (
                           SELECT 1 FROM appointments e
                           WHERE e.patient_id = v.patient_id AND COALESCE(e.family_member_id, 0) = v.m
                             AND e.status = 'COMPLETED' AND e.start_at < ?)) AS returning
                FROM visited v
                """, from, to, from);
        long persons = num(pt.get("persons"));
        long returning = num(pt.get("returning"));

        Map<String, Object> check = jdbc.queryForMap("""
                SELECT COALESCE(AVG(i.amount - i.discount), 0) AS avg_check
                FROM invoices i JOIN appointments a ON a.id = i.appointment_id
                WHERE i.status <> 'CANCELLED' AND a.status = 'COMPLETED' AND a.start_at >= ? AND a.start_at < ?
                """, from, to);
        BigDecimal rating = jdbc.queryForObject(
                "SELECT ROUND(AVG(rating)::numeric, 2) FROM reviews WHERE created_at >= ? AND created_at < ?",
                BigDecimal.class, from, to);

        return new Core(cashIn, BigDecimal.valueOf(completed), BigDecimal.valueOf(persons - returning),
                ((BigDecimal) check.get("avg_check")).setScale(0, RoundingMode.HALF_UP),
                pct(returning, persons), pct(noShow, completed + noShow), pct(cancelled, total), rating);
    }

    // ---------------- 12 oylik trend ----------------

    List<ManagementReport.MonthRow> months(LocalDate to) {
        LocalDate last = to.withDayOfMonth(1);
        LocalDate first = last.minusMonths(11);
        LocalDateTime start = first.atStartOfDay();
        LocalDateTime end = last.plusMonths(1).atStartOfDay();
        return jdbc.query("""
                WITH m AS (
                    SELECT CAST(generate_series(CAST(? AS date), CAST(? AS date), interval '1 month') AS date) AS month
                ), cash AS (
                    SELECT date_trunc('month', paid_at) AS month, SUM(amount) AS amount FROM (
                        SELECT paid_at, amount FROM payments WHERE method <> 'PACKAGE' AND paid_at >= ? AND paid_at < ?
                        UNION ALL
                        SELECT paid_at, amount FROM package_payments WHERE paid_at >= ? AND paid_at < ?
                    ) x GROUP BY 1
                ), visits AS (
                    SELECT date_trunc('month', start_at) AS month, COUNT(*) AS cnt FROM appointments
                    WHERE status = 'COMPLETED' AND start_at >= ? AND start_at < ? GROUP BY 1
                ), firsts AS (
                    SELECT date_trunc('month', MIN(start_at)) AS month FROM appointments
                    WHERE status = 'COMPLETED' GROUP BY patient_id, COALESCE(family_member_id, 0)
                ), fresh AS (
                    SELECT month, COUNT(*) AS cnt FROM firsts GROUP BY month
                )
                SELECT m.month, COALESCE(c.amount, 0) AS revenue, COALESCE(v.cnt, 0) AS visits, COALESCE(f.cnt, 0) AS fresh
                FROM m
                LEFT JOIN cash c ON CAST(c.month AS date) = m.month
                LEFT JOIN visits v ON CAST(v.month AS date) = m.month
                LEFT JOIN fresh f ON CAST(f.month AS date) = m.month
                ORDER BY m.month
                """, (rs, i) -> new ManagementReport.MonthRow(rs.getDate("month").toLocalDate(),
                        rs.getBigDecimal("revenue"), rs.getLong("visits"), rs.getLong("fresh")),
                first, last, start, end, start, end, start, end);
    }

    // ---------------- shifokorlar ----------------

    List<ManagementReport.DoctorRow> doctors(Period p) {
        LocalDateTime from = p.fromAt();
        LocalDateTime to = p.toAt();
        return jdbc.query("""
                WITH a AS (
                    SELECT doctor_id,
                           COUNT(*) FILTER (WHERE status <> 'CANCELLED') AS visits,
                           COUNT(*) FILTER (WHERE status = 'COMPLETED') AS completed,
                           COUNT(*) FILTER (WHERE status = 'NO_SHOW') AS no_show
                    FROM appointments WHERE start_at >= ? AND start_at < ? GROUP BY doctor_id
                ), pay AS (
                    SELECT i.doctor_id, SUM(p.amount) AS revenue
                    FROM payments p JOIN invoices i ON i.id = p.invoice_id
                    WHERE p.paid_at >= ? AND p.paid_at < ? GROUP BY i.doctor_id
                ), chk AS (
                    SELECT i.doctor_id, AVG(i.amount - i.discount) AS avg_check
                    FROM invoices i JOIN appointments ap ON ap.id = i.appointment_id
                    WHERE i.status <> 'CANCELLED' AND ap.status = 'COMPLETED' AND ap.start_at >= ? AND ap.start_at < ?
                    GROUP BY i.doctor_id
                ), rev AS (
                    SELECT doctor_id, AVG(rating) AS rating, COUNT(*) AS cnt FROM reviews GROUP BY doctor_id
                ), seen AS (
                    SELECT DISTINCT doctor_id, patient_id, COALESCE(family_member_id, 0) AS m
                    FROM appointments WHERE status = 'COMPLETED' AND start_at >= ? AND start_at < ?
                ), ret AS (
                    SELECT s.doctor_id, COUNT(*) AS persons,
                           COUNT(*) FILTER (WHERE EXISTS (
                               SELECT 1 FROM appointments e
                               WHERE e.doctor_id = s.doctor_id AND e.patient_id = s.patient_id
                                 AND COALESCE(e.family_member_id, 0) = s.m
                                 AND e.status = 'COMPLETED' AND e.start_at < ?)) AS returning
                    FROM seen s GROUP BY s.doctor_id
                )
                SELECT d.id, u.full_name, sp.name AS specialty,
                       COALESCE(a.visits, 0) AS visits, COALESCE(a.completed, 0) AS completed,
                       COALESCE(a.no_show, 0) AS no_show, COALESCE(pay.revenue, 0) AS revenue,
                       COALESCE(chk.avg_check, 0) AS avg_check, rev.rating, COALESCE(rev.cnt, 0) AS reviews,
                       COALESCE(ret.persons, 0) AS persons, COALESCE(ret.returning, 0) AS returning
                FROM doctors d
                JOIN users u ON u.id = d.user_id
                JOIN specialties sp ON sp.id = d.specialty_id
                LEFT JOIN a ON a.doctor_id = d.id
                LEFT JOIN pay ON pay.doctor_id = d.id
                LEFT JOIN chk ON chk.doctor_id = d.id
                LEFT JOIN rev ON rev.doctor_id = d.id
                LEFT JOIN ret ON ret.doctor_id = d.id
                WHERE d.active OR COALESCE(a.visits, 0) > 0
                ORDER BY revenue DESC, visits DESC, u.full_name
                """, (rs, i) -> {
                    long completed = rs.getLong("completed");
                    long noShow = rs.getLong("no_show");
                    BigDecimal rating = rs.getBigDecimal("rating");
                    return new ManagementReport.DoctorRow(rs.getLong("id"), rs.getString("full_name"),
                            rs.getString("specialty"), rs.getLong("visits"), completed,
                            rs.getBigDecimal("revenue"), rs.getBigDecimal("avg_check").setScale(0, RoundingMode.HALF_UP),
                            pct(noShow, completed + noShow).doubleValue(),
                            rating == null ? null : rating.setScale(2, RoundingMode.HALF_UP).doubleValue(),
                            rs.getLong("reviews"), pct(rs.getLong("returning"), rs.getLong("persons")).doubleValue());
                },
                from, to, from, to, from, to, from, to, from);
    }

    // ---------------- pul oqimi ----------------

    ManagementReport.Money money(Period p, BigDecimal debt) {
        LocalDateTime from = p.fromAt();
        LocalDateTime to = p.toAt();
        Map<String, BigDecimal> byMethod = new LinkedHashMap<>();
        for (String m : List.of("CASH", "CARD", "TRANSFER")) byMethod.put(m, ZERO);
        jdbc.query("""
                SELECT method, SUM(amount) AS total FROM (
                    SELECT method, amount FROM payments WHERE method <> 'PACKAGE' AND paid_at >= ? AND paid_at < ?
                    UNION ALL
                    SELECT method, amount FROM package_payments WHERE paid_at >= ? AND paid_at < ?
                ) x GROUP BY method
                """, rs -> {
            byMethod.put(rs.getString("method"), rs.getBigDecimal("total"));
        }, from, to, from, to);

        Map<String, Object> m = jdbc.queryForMap("""
                SELECT
                  (SELECT COALESCE(SUM(amount), 0) FROM package_payments WHERE amount > 0 AND paid_at >= ? AND paid_at < ?) AS package_sales,
                  (SELECT COALESCE(SUM(amount), 0) FROM payments WHERE method = 'PACKAGE' AND paid_at >= ? AND paid_at < ?) AS from_packages,
                  (SELECT COALESCE(-SUM(amount), 0) FROM payments WHERE amount < 0 AND paid_at >= ? AND paid_at < ?)
                    + (SELECT COALESCE(-SUM(amount), 0) FROM package_payments WHERE amount < 0 AND paid_at >= ? AND paid_at < ?) AS refunds,
                  (SELECT COALESCE(SUM(discount), 0) FROM promo_redemptions WHERE created_at >= ? AND created_at < ?) AS promo
                """, from, to, from, to, from, to, from, to, from, to);
        Map<String, Object> billing = jdbc.queryForMap("""
                SELECT COALESCE(SUM(i.amount - i.discount), 0) AS billed, COALESCE(SUM(i.discount), 0) AS discounts
                FROM invoices i JOIN appointments a ON a.id = i.appointment_id
                WHERE i.status <> 'CANCELLED' AND a.start_at >= ? AND a.start_at < ?
                """, from, to);
        BigDecimal cashIn = byMethod.values().stream().reduce(BigDecimal.ZERO, BigDecimal::add);
        return new ManagementReport.Money(cashIn, byMethod, (BigDecimal) m.get("package_sales"),
                (BigDecimal) m.get("from_packages"), (BigDecimal) m.get("refunds"), (BigDecimal) billing.get("billed"),
                (BigDecimal) billing.get("discounts"), (BigDecimal) m.get("promo"), debt);
    }

    // ---------------- marketing: paketlar, promo-kodlar, do'st taklifi ----------------

    ManagementReport.Marketing marketing(Period p) {
        LocalDateTime from = p.fromAt();
        LocalDateTime to = p.toAt();
        Map<String, Object> m = jdbc.queryForMap("""
                SELECT
                  (SELECT COUNT(*) FROM patient_packages WHERE purchased_at >= ? AND purchased_at < ?) AS sold,
                  (SELECT COALESCE(SUM(price), 0) FROM patient_packages WHERE purchased_at >= ? AND purchased_at < ?) AS sold_amount,
                  (SELECT COUNT(*) FROM package_usages WHERE used_at >= ? AND used_at < ?) AS used,
                  (SELECT COUNT(*) FROM promo_redemptions WHERE created_at >= ? AND created_at < ?) AS promo_uses,
                  (SELECT COALESCE(SUM(discount), 0) FROM promo_redemptions WHERE created_at >= ? AND created_at < ?) AS promo_discount,
                  (SELECT COUNT(*) FROM users WHERE referred_by IS NOT NULL AND created_at >= ? AND created_at < ?) AS invited,
                  (SELECT COUNT(*) FROM users u WHERE u.referred_by IS NOT NULL AND u.created_at >= ? AND u.created_at < ?
                      AND EXISTS (SELECT 1 FROM invoices i WHERE i.patient_id = u.id AND i.status = 'PAID')) AS invited_paid
                """, from, to, from, to, from, to, from, to, from, to, from, to, from, to);
        List<ManagementReport.PromoRow> top = jdbc.query("""
                SELECT c.code, c.description, COUNT(*) AS uses, SUM(r.discount) AS discount,
                       COALESCE(SUM(i.amount - i.discount), 0) AS billed
                FROM promo_redemptions r
                JOIN promo_codes c ON c.id = r.promo_id
                LEFT JOIN invoices i ON i.id = r.invoice_id
                WHERE r.created_at >= ? AND r.created_at < ?
                GROUP BY c.code, c.description
                ORDER BY uses DESC, discount DESC LIMIT 10
                """, (rs, i) -> new ManagementReport.PromoRow(rs.getString("code"), rs.getString("description"),
                rs.getLong("uses"), rs.getBigDecimal("discount"), rs.getBigDecimal("billed")), from, to);
        return new ManagementReport.Marketing(num(m.get("sold")), (BigDecimal) m.get("sold_amount"), num(m.get("used")),
                num(m.get("promo_uses")), (BigDecimal) m.get("promo_discount"), top, num(m.get("invited")),
                num(m.get("invited_paid")));
    }

    // ---------------- CRM samaradorligi ----------------

    ManagementReport.Crm crm(Period p) {
        Map<String, Object> m = jdbc.queryForMap("""
                WITH c AS (
                    SELECT patient_id, outcome, created_at FROM crm_contacts WHERE created_at >= ? AND created_at < ?
                )
                SELECT COUNT(*) AS contacts,
                       COUNT(DISTINCT patient_id) AS patients,
                       COUNT(*) FILTER (WHERE outcome IN ('REACHED', 'BOOKED')) AS reached,
                       COUNT(*) FILTER (WHERE outcome = 'NO_ANSWER') AS no_answer,
                       (SELECT COUNT(DISTINCT c2.patient_id) FROM c c2
                         WHERE EXISTS (SELECT 1 FROM appointments a
                                       WHERE a.patient_id = c2.patient_id AND a.status <> 'CANCELLED'
                                         AND a.created_at >= c2.created_at
                                         AND a.created_at < c2.created_at + interval '14 days')) AS booked
                FROM c
                """, p.fromAt(), p.toAt());
        long patients = num(m.get("patients"));
        long booked = num(m.get("booked"));
        return new ManagementReport.Crm(num(m.get("contacts")), patients, num(m.get("reached")),
                num(m.get("no_answer")), booked, pct(booked, patients).doubleValue());
    }

    // ---------------- band soatlar ----------------

    List<ManagementReport.HeatCell> heatmap(Period p) {
        return jdbc.query("""
                SELECT CAST(EXTRACT(ISODOW FROM start_at) AS int) AS wd, CAST(EXTRACT(HOUR FROM start_at) AS int) AS hr,
                       COUNT(*) AS cnt
                FROM appointments WHERE status <> 'CANCELLED' AND start_at >= ? AND start_at < ?
                GROUP BY 1, 2 ORDER BY 1, 2
                """, (rs, i) -> new ManagementReport.HeatCell(rs.getInt("wd"), rs.getInt("hr"), rs.getLong("cnt")),
                p.fromAt(), p.toAt());
    }

    // ---------------- yordamchi ----------------

    static BigDecimal pct(long part, long whole) {
        if (whole == 0) return BigDecimal.ZERO.setScale(1);
        return BigDecimal.valueOf(part * 100.0 / whole).setScale(1, RoundingMode.HALF_UP);
    }

    private BigDecimal money(String sql, Object... args) {
        BigDecimal v = jdbc.queryForObject(sql, BigDecimal.class, args);
        return v == null ? ZERO : v;
    }

    private static long num(Object o) {
        return o == null ? 0 : ((Number) o).longValue();
    }
}
