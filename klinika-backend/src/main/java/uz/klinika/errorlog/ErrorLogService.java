package uz.klinika.errorlog;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import uz.klinika.security.CurrentUser;
import uz.klinika.session.Tokens;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Xatolar jurnali (16.6): brauzerda sahifa buzilsa (frontend yuboradi) yoki serverda kutilmagan xato bo'lsa,
 * admin "Tizim" sahifasida ko'radi. Aks holda foydalanuvchida nimadir buzilgani hech kimga ma'lum bo'lmasdi.
 *
 * Bir xil xato (manba + xabar + birinchi stack qatori) bitta yozuv bo'ladi, takrorlanganda hisoblagich oshadi.
 * Jadval cheksiz o'smaydi: ochiq yozuvlar 500 tadan oshsa, yangi brauzer xatolari qabul qilinmaydi,
 * 90 kundan eski yozuvlar har kecha o'chiriladi. Jurnal yozilmasa ham asosiy ish to'xtamaydi.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ErrorLogService {

    static final int MAX_OPEN = 500;
    static final int KEEP_DAYS = 90;

    private final JdbcTemplate jdbc;
    private final Clock clock;
    private final uz.klinika.telegram.StaffAlerts staffAlerts;

    public void server(Throwable ex, String path) {
        StringWriter sw = new StringWriter();
        ex.printStackTrace(new PrintWriter(sw));
        String firstFrame = ex.getStackTrace().length > 0 ? ex.getStackTrace()[0].toString() : "";
        String message = ex.getClass().getSimpleName() + (ex.getMessage() == null ? "" : ": " + ex.getMessage());
        record("SERVER", message, sw.toString(), firstFrame, path, null, null);
    }

    /**
     * Xat yuborilmadi (16.9): sabab turi (AUTH, CONNECT ...) bo'yicha bitta yozuv, server javobidagi o'zgaruvchan
     * raqamlar yozuvlarni ko'paytirmaydi. Alohida tranzaksiyada: ro'yxatdan o'tish bekor bo'lsa ham jurnalda qoladi.
     */
    @org.springframework.transaction.annotation.Transactional(
            propagation = org.springframework.transaction.annotation.Propagation.REQUIRES_NEW)
    public void mail(String category, String message, String detail) {
        record("SERVER", "Email yuborilmadi: " + message, detail, "mail:" + category, "email", null, null);
    }

    public void client(String message, String stack, String path, String userAgent, String version) {
        String firstLine = stack == null ? "" : stack.lines().skip(1).findFirst().orElse("").trim();
        record("CLIENT", message, stack, firstLine, path, userAgent, version);
    }

    private void record(String source, String message, String detail, String where, String path, String ua, String version) {
        try {
            String msg = cut(message == null || message.isBlank() ? "(xabarsiz xato)" : message, 500);
            String fingerprint = Tokens.sha256(source + "|" + msg + "|" + where);
            LocalDateTime now = LocalDateTime.now(clock);
            Long userId = currentUserId();
            int updated = jdbc.update("""
                    UPDATE error_events SET occurrences = occurrences + 1, last_seen = ?, path = ?,
                           user_id = COALESCE(?, user_id), user_agent = COALESCE(?, user_agent), app_version = COALESCE(?, app_version)
                    WHERE fingerprint = ? AND NOT resolved""",
                    now, cut(path, 300), userId, cut(ua, 300), cut(version, 20), fingerprint);
            if (updated > 0) return;
            if ("CLIENT".equals(source) && openCount() >= MAX_OPEN) return;
            if ("SERVER".equals(source)) { // yangi turdagi server xatosi: adminlar Telegram'da biladi
                staffAlerts.admins("🛑 Serverda yangi xato: " + cut(msg, 200) + "\nSaytda: Tizim → Xatolar.",
                        "🛑 Новая ошибка на сервере: " + cut(msg, 200) + "\nНа сайте: Система → Ошибки.",
                        "🛑 New server error: " + cut(msg, 200) + "\nSee System → Errors.");
            }
            jdbc.update("""
                    INSERT INTO error_events (source, fingerprint, message, detail, path, user_id, user_agent, app_version,
                                              occurrences, first_seen, last_seen)
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?, 1, ?, ?)
                    ON CONFLICT (fingerprint) WHERE NOT resolved
                    DO UPDATE SET occurrences = error_events.occurrences + 1, last_seen = EXCLUDED.last_seen""",
                    source, fingerprint, msg, cut(detail, 8000), cut(path, 300), userId, cut(ua, 300), cut(version, 20), now, now);
        } catch (RuntimeException e) {
            log.warn("Xatolar jurnaliga yozilmadi: {}", e.getMessage());
        }
    }

    public List<ErrorEventResponse> list(boolean resolved) {
        return jdbc.query("""
                SELECT e.id, e.source, e.message, e.detail, e.path, e.user_agent, e.app_version, e.occurrences,
                       e.first_seen, e.last_seen, e.resolved, u.full_name
                FROM error_events e LEFT JOIN users u ON u.id = e.user_id
                WHERE e.resolved = ? ORDER BY e.last_seen DESC LIMIT 200""",
                (rs, i) -> new ErrorEventResponse(rs.getLong("id"), rs.getString("source"), rs.getString("message"),
                        rs.getString("detail"), rs.getString("path"), rs.getString("user_agent"), rs.getString("app_version"),
                        rs.getInt("occurrences"), rs.getTimestamp("first_seen").toLocalDateTime(),
                        rs.getTimestamp("last_seen").toLocalDateTime(), rs.getBoolean("resolved"), rs.getString("full_name")),
                resolved);
    }

    public long openCount() {
        Long n = jdbc.queryForObject("SELECT COUNT(*) FROM error_events WHERE NOT resolved", Long.class);
        return n == null ? 0 : n;
    }

    /** "Tuzatildi" belgisi. Xato yana takrorlansa, yangi yozuv bo'lib qaytadi. */
    public void resolve(Long id) {
        jdbc.update("UPDATE error_events SET resolved = TRUE WHERE id = ?", id);
    }

    public int resolveAll() {
        return jdbc.update("UPDATE error_events SET resolved = TRUE WHERE NOT resolved");
    }

    @Scheduled(cron = "0 40 3 * * *", zone = "Asia/Tashkent")
    public void cleanup() {
        int n = jdbc.update("DELETE FROM error_events WHERE last_seen < ?", LocalDateTime.now(clock).minusDays(KEEP_DAYS));
        if (n > 0) log.info("Xatolar jurnalidan {} ta eski yozuv o'chirildi", n);
    }

    private static Long currentUserId() {
        var auth = SecurityContextHolder.getContext().getAuthentication();
        return auth != null && auth.getPrincipal() instanceof CurrentUser cu ? cu.id() : null;
    }

    private static String cut(String s, int max) {
        if (s == null) return null;
        return s.length() <= max ? s : s.substring(0, max);
    }
}
