package uz.klinika.visits;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.sql.Date;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * Sayt tashriflari (16.12). Har bir sahifa ochilishi: kun + anonim tashrifchi + sahifa bo'yicha bitta qator
 * (qayta ochilsa views oshadi). Anonim: brauzer o'zi yaratgan tasodifiy identifikatorning xeshi — IP, ism yoki
 * email saqlanmaydi; botlar (qidiruv tizimlari, havola oldindan ko'rish) hisoblanmaydi.
 * 400 kundan eski qatorlar har kecha tozalanadi (kunlik yig'indilar uchun yetarli).
 */
@Service
public class VisitService {

    static final int KEEP_DAYS = 400;
    static final int ONLINE_MINUTES = 5;
    private static final Pattern BOT = Pattern.compile(
            "bot|crawl|spider|slurp|headless|lighthouse|preview|facebookexternalhit|whatsapp|telegram|curl|wget|python|java/|okhttp|monitor",
            Pattern.CASE_INSENSITIVE);
    private static final Pattern VISITOR = Pattern.compile("[A-Za-z0-9-]{8,64}");

    private final JdbcTemplate jdbc;
    private final Clock clock;
    private final byte[] salt;
    private final String ownHost;

    public VisitService(JdbcTemplate jdbc, Clock clock, @Value("${app.jwt.secret:visits}") String secret,
                        @Value("${app.mail.site-url:}") String siteUrl) {
        this.jdbc = jdbc;
        this.clock = clock;
        this.salt = ("visits:" + secret).getBytes(StandardCharsets.UTF_8);
        this.ownHost = host(siteUrl);
    }

    /** Sahifa ochildi. false: hisoblanmadi (bot yoki noto'g'ri identifikator). */
    @Transactional
    public boolean record(String visitorId, String path, String referrer, String userAgent, String role) {
        if (visitorId == null || !VISITOR.matcher(visitorId).matches()) return false;
        if (userAgent == null || userAgent.isBlank() || BOT.matcher(userAgent).find()) return false;
        String ref = host(referrer);
        if (ref != null && ref.equals(ownHost)) ref = null;
        LocalDateTime now = LocalDateTime.now(clock);
        jdbc.update("""
                INSERT INTO site_visits (day, visitor, path, device, role, referrer, views, first_at, last_at)
                VALUES (?, ?, ?, ?, ?, ?, 1, ?, ?)
                ON CONFLICT (day, visitor, path) DO UPDATE SET views = site_visits.views + 1, last_at = EXCLUDED.last_at,
                    role = CASE WHEN EXCLUDED.role <> 'GUEST' THEN EXCLUDED.role ELSE site_visits.role END
                """, Date.valueOf(now.toLocalDate()), hash(visitorId), normalize(path), device(userAgent),
                role == null ? "GUEST" : role, ref, Timestamp.valueOf(now), Timestamp.valueOf(now));
        return true;
    }

    public record Day(LocalDate date, long visitors, long views) {
    }

    public record Row(String label, long value) {
    }

    public record Stats(int days, long online, long todayVisitors, long todayViews, long yesterdayVisitors,
                        long periodVisitors, long periodViews, long newVisitors, long returningVisitors,
                        double viewsPerVisitor, List<Day> daily, List<Row> pages, List<Row> devices,
                        List<Row> referrers, List<Row> audience) {
    }

    @Transactional(readOnly = true)
    public Stats stats(int days) {
        int d = Math.max(7, Math.min(days, 365));
        LocalDate today = LocalDate.now(clock);
        LocalDate from = today.minusDays(d - 1L);
        Date f = Date.valueOf(from);
        long online = count("SELECT count(DISTINCT visitor) FROM site_visits WHERE last_at >= ?",
                Timestamp.valueOf(LocalDateTime.now(clock).minusMinutes(ONLINE_MINUTES)));
        Map<LocalDate, Day> byDay = new LinkedHashMap<>();
        for (LocalDate x = from; !x.isAfter(today); x = x.plusDays(1)) byDay.put(x, new Day(x, 0, 0));
        jdbc.query("SELECT day, count(DISTINCT visitor) v, sum(views) w FROM site_visits WHERE day >= ? GROUP BY day",
                rs -> {
                    LocalDate day = rs.getDate("day").toLocalDate();
                    byDay.put(day, new Day(day, rs.getLong("v"), rs.getLong("w")));
                }, f);
        Day todayRow = byDay.get(today);
        Day yesterday = byDay.getOrDefault(today.minusDays(1), new Day(today.minusDays(1), 0, 0));
        long periodVisitors = count("SELECT count(DISTINCT visitor) FROM site_visits WHERE day >= ?", f);
        long periodViews = count("SELECT COALESCE(sum(views), 0) FROM site_visits WHERE day >= ?", f);
        // Yangi: shu davrdan oldin hech qachon kelmagan tashrifchi
        long newVisitors = count("""
                SELECT count(DISTINCT v.visitor) FROM site_visits v WHERE v.day >= ?
                   AND NOT EXISTS (SELECT 1 FROM site_visits o WHERE o.visitor = v.visitor AND o.day < ?)
                """, f, f);
        List<Row> pages = rows("""
                SELECT path, count(DISTINCT visitor) n FROM site_visits WHERE day >= ?
                 GROUP BY path ORDER BY n DESC, path LIMIT 10
                """, f);
        List<Row> devices = rows("""
                SELECT device, count(DISTINCT visitor) n FROM site_visits WHERE day >= ? GROUP BY device ORDER BY n DESC
                """, f);
        List<Row> referrers = rows("""
                SELECT referrer, count(DISTINCT visitor) n FROM site_visits WHERE day >= ? AND referrer IS NOT NULL
                 GROUP BY referrer ORDER BY n DESC LIMIT 8
                """, f);
        // Kimlar: mehmon / bemor / xodim (tashrifchi kunlik eng "yuqori" holati bo'yicha)
        List<Row> audience = rows("""
                SELECT CASE WHEN role = 'GUEST' THEN 'GUEST' WHEN role = 'PATIENT' THEN 'PATIENT' ELSE 'STAFF' END AS who,
                       count(DISTINCT visitor) n
                  FROM site_visits WHERE day >= ? GROUP BY who ORDER BY n DESC
                """, f);
        double perVisitor = periodVisitors == 0 ? 0 : Math.round(periodViews * 10.0 / periodVisitors) / 10.0;
        return new Stats(d, online, todayRow.visitors(), todayRow.views(), yesterday.visitors(), periodVisitors, periodViews,
                newVisitors, Math.max(periodVisitors - newVisitors, 0), perVisitor, new ArrayList<>(byDay.values()),
                pages, devices, referrers, audience);
    }

    /** Telegram va bosh sahifa uchun qisqa: bugun, kecha, hozir saytda. */
    @Transactional(readOnly = true)
    public long[] today() {
        LocalDate today = LocalDate.now(clock);
        return new long[]{
                count("SELECT count(DISTINCT visitor) FROM site_visits WHERE day = ?", Date.valueOf(today)),
                count("SELECT COALESCE(sum(views), 0) FROM site_visits WHERE day = ?", Date.valueOf(today)),
                count("SELECT count(DISTINCT visitor) FROM site_visits WHERE day = ?", Date.valueOf(today.minusDays(1))),
                count("SELECT count(DISTINCT visitor) FROM site_visits WHERE last_at >= ?",
                        Timestamp.valueOf(LocalDateTime.now(clock).minusMinutes(ONLINE_MINUTES)))};
    }

    @Scheduled(cron = "0 20 4 * * *", zone = "Asia/Tashkent")
    public void cleanup() {
        jdbc.update("DELETE FROM site_visits WHERE day < ?", Date.valueOf(LocalDate.now(clock).minusDays(KEEP_DAYS)));
    }

    // ---------- yordamchi ----------

    /** "/patients/12?x" -> "/patients/:id", "/verify/9f3a..." -> "/verify/:token". */
    static String normalize(String path) {
        if (path == null || path.isBlank() || path.charAt(0) != '/') return "/";
        String p = path.split("[?#]", 2)[0].toLowerCase(Locale.ROOT);
        p = p.replaceAll("/\\d+(?=/|$)", "/:id")
                .replaceAll("/[0-9a-f]{12,}(?=/|$)", "/:token")
                .replaceAll("/[a-z0-9_-]{24,}(?=/|$)", "/:token")
                .replaceAll("[^a-z0-9/:_.-]", "");
        if (p.length() > 1 && p.endsWith("/")) p = p.substring(0, p.length() - 1);
        return p.length() > 80 ? p.substring(0, 80) : p;
    }

    static String device(String ua) {
        String u = ua.toLowerCase(Locale.ROOT);
        if (u.contains("ipad") || u.contains("tablet") || (u.contains("android") && !u.contains("mobile"))) return "tablet";
        if (u.contains("mobi") || u.contains("iphone") || u.contains("android")) return "mobile";
        return "desktop";
    }

    /** Havoladan faqat sayt nomi: "https://www.google.com/search?q=..." -> "google.com". */
    static String host(String url) {
        if (url == null || url.isBlank()) return null;
        try {
            String h = URI.create(url.trim()).getHost();
            if (h == null) return null;
            h = h.toLowerCase(Locale.ROOT);
            if (h.startsWith("www.")) h = h.substring(4);
            if (h.startsWith("m.")) h = h.substring(2);
            return h.length() > 80 ? h.substring(0, 80) : h;
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    private String hash(String visitorId) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            md.update(salt);
            return HexFormat.of().formatHex(md.digest(visitorId.getBytes(StandardCharsets.UTF_8))).substring(0, 40);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private long count(String sql, Object... args) {
        Long n = jdbc.queryForObject(sql, Long.class, args);
        return n == null ? 0 : n;
    }

    private List<Row> rows(String sql, Object... args) {
        return jdbc.query(sql, (rs, i) -> new Row(rs.getString(1), rs.getLong(2)), args);
    }
}
