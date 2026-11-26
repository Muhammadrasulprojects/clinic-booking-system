package uz.klinika.system;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import java.sql.Timestamp;
import java.time.Clock;
import java.time.LocalDateTime;

/**
 * Audit jurnalini arxivlash: belgilangan muddatdan (standart 730 kun = 2 yil) eski yozuvlar
 * audit_log'dan audit_log_archive'ga ko'chiriladi. Yozuvlar o'chirilmaydi, faqat asosiy jadval kichik qoladi:
 * jurnal sahifasi, filtrlar va indekslar tez ishlaydi. Arxiv ham zaxira nusxaga kiradi.
 *
 * Ko'chirish 5000 tadan bo'laklab, har bo'lak alohida tranzaksiyada: katta jadvalni uzoq qulflab qo'ymaydi.
 * Shu yerda eskirgan parol tiklash havolalari ham tozalanadi.
 */
@Slf4j
@Service
public class AuditArchiveService {

    static final int BATCH = 5000;

    private final JdbcTemplate jdbc;
    private final TransactionTemplate tx;
    private final Clock clock;
    private final int retentionDays;

    public AuditArchiveService(JdbcTemplate jdbc, TransactionTemplate tx, Clock clock,
                               @Value("${app.audit.retention-days:730}") int retentionDays) {
        this.jdbc = jdbc;
        this.tx = tx;
        this.clock = clock;
        this.retentionDays = Math.max(retentionDays, 30);
    }

    public record Stats(long live, long archived, LocalDateTime oldestLive, LocalDateTime oldestArchived,
                        int retentionDays) {
    }

    public int retentionDays() {
        return retentionDays;
    }

    @Scheduled(cron = "0 45 3 * * *", zone = "Asia/Tashkent")
    public void nightly() {
        int moved = archive();
        int tokens = jdbc.update("DELETE FROM password_reset_tokens WHERE expires_at < ?",
                Timestamp.valueOf(LocalDateTime.now(clock).minusDays(7)));
        if (moved > 0 || tokens > 0) log.info("Arxivlash: audit {} ta yozuv, eskirgan havolalar {} ta", moved, tokens);
    }

    /** Qaytadi: arxivga ko'chirilgan yozuvlar soni. */
    public int archive() {
        Timestamp before = Timestamp.valueOf(LocalDateTime.now(clock).minusDays(retentionDays));
        int total = 0;
        while (true) {
            Integer moved = tx.execute(status -> jdbc.update("""
                    WITH moved AS (
                        DELETE FROM audit_log
                        WHERE id IN (SELECT id FROM audit_log WHERE created_at < ? ORDER BY id LIMIT ?)
                        RETURNING *
                    )
                    INSERT INTO audit_log_archive SELECT moved.*, now() FROM moved
                    """, before, BATCH));
            int count = moved == null ? 0 : moved;
            total += count;
            if (count < BATCH) return total;
        }
    }

    public Stats stats() {
        return jdbc.queryForObject("""
                        SELECT (SELECT count(*) FROM audit_log)                AS live,
                               (SELECT count(*) FROM audit_log_archive)        AS archived,
                               (SELECT min(created_at) FROM audit_log)         AS oldest_live,
                               (SELECT min(created_at) FROM audit_log_archive) AS oldest_archived
                        """,
                (rs, i) -> new Stats(rs.getLong("live"), rs.getLong("archived"),
                        toLocal(rs.getTimestamp("oldest_live")), toLocal(rs.getTimestamp("oldest_archived")),
                        retentionDays));
    }

    private static LocalDateTime toLocal(Timestamp t) {
        return t == null ? null : t.toLocalDateTime();
    }
}
