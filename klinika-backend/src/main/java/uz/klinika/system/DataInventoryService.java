package uz.klinika.system;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import uz.klinika.common.World;

import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 16.12: "Hamma narsa saqlanmoqda" — admin bir qarashda ko'radi: bazada nechta bemor, qabul, to'lov, tahlil fayli,
 * ma'lumotnoma, tibbiy yozuv va jurnal yozuvi bor (arxiv bilan birga), nechta fayl "o'chirilgan" (lekin saqlangan)
 * va nusxa oxirgi marta qachon kompyuterdan tashqariga yuklab olingan.
 * Sonlar shu dunyoniki (haqiqiy yoki demo), jurnal esa butun tizimniki.
 */
@Service
@RequiredArgsConstructor
public class DataInventoryService {

    private final JdbcTemplate jdbc;
    private final World world;

    public record Inventory(Map<String, Long> counts, LocalDateTime lastDownload) {
    }

    @Transactional(readOnly = true)
    public Inventory inventory() {
        boolean demo = world.demo();
        Map<String, Long> counts = new LinkedHashMap<>();
        counts.put("patients", count("SELECT count(*) FROM users WHERE role = 'PATIENT' AND demo = ?", demo));
        counts.put("family", count("SELECT count(*) FROM family_members f JOIN users u ON u.id = f.owner_id WHERE u.demo = ?", demo));
        counts.put("staff", count("SELECT count(*) FROM users WHERE role <> 'PATIENT' AND demo = ?", demo));
        counts.put("appointments", count("SELECT count(*) FROM appointments a JOIN users u ON u.id = a.patient_id WHERE u.demo = ?", demo));
        counts.put("records", count("SELECT count(*) FROM medical_records r JOIN appointments a ON a.id = r.appointment_id "
                + "JOIN users u ON u.id = a.patient_id WHERE u.demo = ?", demo));
        counts.put("payments", count("SELECT count(*) FROM payments p JOIN invoices i ON i.id = p.invoice_id "
                + "JOIN users u ON u.id = i.patient_id WHERE u.demo = ?", demo));
        counts.put("labFiles", count("SELECT count(*) FROM lab_results r JOIN users u ON u.id = r.patient_id "
                + "WHERE r.deleted_at IS NULL AND u.demo = ?", demo));
        counts.put("labDeleted", count("SELECT count(*) FROM lab_results r JOIN users u ON u.id = r.patient_id "
                + "WHERE r.deleted_at IS NOT NULL AND u.demo = ?", demo));
        counts.put("certificates", count("SELECT count(*) FROM certificates c JOIN users u ON u.id = c.patient_id WHERE u.demo = ?", demo));
        counts.put("audit", count("SELECT (SELECT count(*) FROM audit_log) + (SELECT count(*) FROM audit_log_archive)"));
        Timestamp last = jdbc.queryForObject("""
                SELECT max(created_at) FROM (SELECT created_at FROM audit_log WHERE action = 'BACKUP_DOWNLOADED'
                                             UNION ALL
                                             SELECT created_at FROM audit_log_archive WHERE action = 'BACKUP_DOWNLOADED') x
                """, Timestamp.class);
        return new Inventory(counts, last == null ? null : last.toLocalDateTime());
    }

    private long count(String sql, Object... args) {
        Long n = jdbc.queryForObject(sql, Long.class, args);
        return n == null ? 0 : n;
    }
}
