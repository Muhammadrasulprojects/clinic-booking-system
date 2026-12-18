package uz.klinika.notification;

import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSenderImpl;
import org.springframework.stereotype.Service;
import uz.klinika.common.I18n;
import uz.klinika.config.AppProperties;
import uz.klinika.errorlog.ErrorLogService;
import uz.klinika.security.SecretBox;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Properties;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Email (SMTP) sozlamalari (16.9).
 *
 * Ikki manba: .env fayli (docker-compose orqali MAIL_* o'zgaruvchilari) va admin panelidagi "Tizim → Email" formasi.
 * Admin panelida saqlangan sozlama bazada turadi (parol SecretBox bilan shifrlangan) va .env dan ustun: sayt qayta
 * ishga tushirilmasdan darhol ishlaydi, versiya yangilanganda ham yo'qolmaydi. "Standartga qaytarish" .env ga qaytaradi.
 *
 * Oxirgi muvaffaqiyatli va muvaffaqiyatsiz yuborish vaqti xotirada saqlanadi: admin sahifasi "email ishlayaptimi"
 * degan savolga javob beradi. Har bir yangi turdagi xato xatolar jurnaliga ham yoziladi (admin Telegram'da biladi).
 */
@Slf4j
@Service
public class MailSettingsService {

    public enum Security { NONE, STARTTLS, SSL }

    /** Amaldagi sozlama. source: "env" (.env / docker-compose) yoki "admin" (admin panelida saqlangan). */
    public record Settings(boolean enabled, String host, int port, Security security, String username, String password,
                           String fromName, String fromAddress, String source) {

        /** Xat yuborish mumkinmi: yoqilgan, server va jo'natuvchi manzili bor. */
        public boolean ready() {
            return enabled && notBlank(host) && notBlank(fromAddress);
        }

        /** "BaxaMed klinikasi" <no-reply@baxamed.uz> */
        public String fromHeader() {
            if (!notBlank(fromName)) return fromAddress;
            return "\"" + fromName.replace("\"", "'") + "\" <" + fromAddress + ">";
        }
    }

    /** Bazadagi ko'rinish (app_settings.value, JSON): parol shifrlangan. */
    public record Stored(boolean enabled, String host, int port, String security, String username, String passwordEnc,
                         String fromName, String fromAddress) {
    }

    /** Admin formasidan keladigan qiymatlar. password bo'sh bo'lsa, avvalgisi qoladi. */
    public record Input(boolean enabled, String host, Integer port, Security security, String username, String password,
                        String fromName, String fromAddress) {
    }

    public record Failure(LocalDateTime at, String kind, String message, String detail) {
    }

    /** Admin sahifasi uchun: parolning o'zi hech qachon qaytarilmaydi. */
    public record View(String source, boolean enabled, String host, int port, Security security, String username,
                       boolean passwordSet, String fromName, String fromAddress, boolean ready,
                       LocalDateTime lastSuccessAt, Failure lastFailure) {
    }

    public record TestResult(boolean ok, String to, String message, String detail) {
    }

    private record Built(Settings settings, JavaMailSenderImpl sender) {
    }

    static final String KEY = "mail";
    private static final ObjectMapper JSON = new ObjectMapper();
    private static final Pattern FROM = Pattern.compile("^\\s*\"?([^\"<]*?)\"?\\s*<\\s*([^>\\s]+)\\s*>\\s*$");
    /** Shaxsiy pochta xizmatlari faqat login manzilidan yuborishga ruxsat beradi (yoki boshqasini almashtiradi). */
    private static final Pattern PERSONAL = Pattern.compile(
            "(?i).*(gmail|googlemail|yandex|mail\\.ru|inbox\\.ru|list\\.ru|bk\\.ru|outlook|office365|hotmail|live\\.com|icloud|me\\.com|zoho|yahoo).*");

    private final JdbcTemplate jdbc;
    private final SecretBox secretBox;
    private final ErrorLogService errorLog;
    private final Clock clock;
    private final Settings env;

    private volatile Settings current;
    private volatile Built built;
    private volatile LocalDateTime lastSuccessAt;
    private volatile Failure lastFailure;

    public MailSettingsService(JdbcTemplate jdbc, SecretBox secretBox, ErrorLogService errorLog, Clock clock,
                               AppProperties props,
                               @Value("${spring.mail.host:}") String host,
                               @Value("${spring.mail.port:587}") String port,
                               @Value("${spring.mail.username:}") String username,
                               @Value("${spring.mail.password:}") String password,
                               @Value("${MAIL_STARTTLS:false}") boolean starttls,
                               @Value("${MAIL_SSL:false}") boolean ssl) {
        this.jdbc = jdbc;
        this.secretBox = secretBox;
        this.errorLog = errorLog;
        this.clock = clock;
        int p = parsePort(port, 587);
        Security security = ssl || p == 465 ? Security.SSL : starttls ? Security.STARTTLS : Security.NONE;
        String[] from = parseFrom(props.mail().from());
        this.env = normalize(new Settings(props.mail().enabled(), host, p, security, username, password, from[0], from[1], "env"));
    }

    // ---------- Amaldagi sozlama ----------

    public Settings current() {
        Settings s = current;
        if (s != null) return s;
        Settings loaded = load();
        if (loaded != null) current = loaded;
        return loaded != null ? loaded : env;
    }

    public boolean ready() {
        return current().ready();
    }

    /** Joriy sozlama bo'yicha tayyor yuboruvchi (sozlama o'zgarsa, yangisi quriladi). */
    public JavaMailSenderImpl sender() {
        Settings s = current();
        Built b = built;
        if (b == null || b.settings() != s) {
            b = new Built(s, build(s));
            built = b;
        }
        return b.sender();
    }

    /** Bitta xatni yuboradi; xato bo'lsa, istisno chiqadi (chaqiruvchi hal qiladi). */
    public void send(String to, String subject, String body) {
        Settings s = current();
        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(s.fromHeader());
        message.setTo(to);
        message.setSubject(subject);
        message.setText(body);
        sender().send(message);
    }

    public void recordSuccess() {
        lastSuccessAt = LocalDateTime.now(clock);
    }

    /** Yuborilmadi: admin sahifasida ko'rinadi va xatolar jurnaliga yoziladi. Qaytadi: oddiy tildagi sabab. */
    public MailErrors.Diagnosis recordFailure(String kind, Throwable ex) {
        Settings s = current();
        MailErrors.Diagnosis d = MailErrors.explain(ex, s);
        lastFailure = new Failure(LocalDateTime.now(clock), kind, d.message(), d.raw());
        log.warn("Xat yuborilmadi ({}, {}:{}): {}", kind, s.host(), s.port(), d.raw());
        try {
            errorLog.mail(d.category(), d.message(), "[" + kind + "] " + s.host() + ":" + s.port() + "\n" + d.raw());
        } catch (RuntimeException e) {
            log.warn("Xatolar jurnaliga yozilmadi: {}", e.getMessage());
        }
        return d;
    }

    // ---------- Admin: ko'rish, saqlash, sinash ----------

    public View view() {
        Settings s = current();
        Failure f = lastFailure;
        Failure shown = f == null ? null : new Failure(f.at(), f.kind(), I18n.tr(f.message()), f.detail());
        return new View(s.source(), s.enabled(), s.host(), s.port(), s.security(), s.username(), notBlank(s.password()),
                s.fromName(), s.fromAddress(), s.ready(), lastSuccessAt, shown);
    }

    public Settings save(Input in, Long adminId) {
        Settings s = fromInput(in, "admin");
        Stored stored = new Stored(s.enabled(), s.host(), s.port(), s.security().name(), s.username(),
                notBlank(s.password()) ? secretBox.encrypt(s.password()) : null, s.fromName(), s.fromAddress());
        String value;
        try {
            value = JSON.writeValueAsString(stored);
        } catch (Exception e) {
            throw new IllegalStateException("Email sozlamasini saqlab bo'lmadi", e);
        }
        jdbc.update("""
                INSERT INTO app_settings (key, value, updated_at, updated_by) VALUES (?, ?, ?, ?)
                ON CONFLICT (key) DO UPDATE SET value = EXCLUDED.value, updated_at = EXCLUDED.updated_at,
                                                updated_by = EXCLUDED.updated_by""",
                KEY, value, LocalDateTime.now(clock), adminId);
        current = s;
        lastFailure = null;
        return s;
    }

    /** Admin panelidagi sozlama o'chiriladi: .env dagi qiymatlar yana ishlaydi. */
    public Settings resetToEnv() {
        jdbc.update("DELETE FROM app_settings WHERE key = ?", KEY);
        current = env;
        lastFailure = null;
        return env;
    }

    /**
     * Saqlashdan oldin sinov: formadagi qiymatlar bilan serverga ulanadi va {@code to} manziliga sinov xatini yuboradi.
     * Natija oddiy tilda; xato bo'lsa, server javobi ham (tafsilot).
     */
    public TestResult test(Input in, String to, String subject, String body) {
        Settings s = fromInput(in, "test");
        if (!notBlank(s.host())) {
            return new TestResult(false, to, "Pochta serveri (host) kiritilmagan", null);
        }
        if (!notBlank(s.fromAddress())) {
            return new TestResult(false, to, "Jo'natuvchi manzili (Kimdan) kiritilmagan", null);
        }
        JavaMailSenderImpl sender = build(s);
        try {
            sender.testConnection();
            SimpleMailMessage message = new SimpleMailMessage();
            message.setFrom(s.fromHeader());
            message.setTo(to);
            message.setSubject(subject);
            message.setText(body);
            sender.send(message);
            return new TestResult(true, to, "Sinov xati yuborildi. Pochtangizni (va \"Spam\" papkasini) tekshiring", null);
        } catch (Exception e) {
            MailErrors.Diagnosis d = MailErrors.explain(e, s);
            return new TestResult(false, to, d.message(), d.raw());
        }
    }

    // ---------- Ichki ----------

    private Settings load() {
        try {
            List<String> rows = jdbc.queryForList("SELECT value FROM app_settings WHERE key = ?", String.class, KEY);
            if (rows.isEmpty()) return env;
            Stored st = JSON.readValue(rows.get(0), Stored.class);
            String password = "";
            if (notBlank(st.passwordEnc())) {
                try {
                    password = secretBox.decrypt(st.passwordEnc());
                } catch (RuntimeException e) {
                    // JWT_SECRET almashgan bo'lsa, parolni ochib bo'lmaydi: admin parolni qaytadan kiritadi
                    log.warn("Email parolini ochib bo'lmadi (JWT_SECRET o'zgarganmi?): admin panelida qaytadan kiriting");
                }
            }
            return normalize(new Settings(st.enabled(), st.host(), st.port(), parseSecurity(st.security()), st.username(),
                    password, st.fromName(), st.fromAddress(), "admin"));
        } catch (Exception e) {
            log.warn("Email sozlamasini bazadan o'qib bo'lmadi, .env dagisi ishlatiladi: {}", e.getMessage());
            return null;
        }
    }

    private Settings fromInput(Input in, String source) {
        Settings old = current();
        String password = notBlank(in.password()) ? in.password() : old.password();
        int port = in.port() == null || in.port() <= 0 ? 587 : in.port();
        Security security = in.security() == null ? Security.STARTTLS : in.security();
        return normalize(new Settings(in.enabled(), in.host(), port, security, in.username(), password,
                in.fromName(), in.fromAddress(), source));
    }

    /** Bo'sh joylar, Gmail ilova parolidagi probellar, jo'natuvchi manzili va standart nom. */
    static Settings normalize(Settings s) {
        String host = trim(s.host());
        String username = trim(s.username());
        String password = s.password() == null ? "" : s.password().strip();
        if (host.toLowerCase(Locale.ROOT).contains("gmail")) {
            password = password.replaceAll("\\s+", ""); // Google ilova parolini "abcd efgh ijkl mnop" ko'rinishida beradi
        }
        String fromName = notBlank(s.fromName()) ? s.fromName().strip() : "BaxaMed klinikasi";
        String fromAddress = trim(s.fromAddress());
        boolean loginIsEmail = username.contains("@");
        if (loginIsEmail && (fromAddress.isEmpty() || PERSONAL.matcher(host).matches())) {
            fromAddress = username; // Gmail, Yandex, Mail.ru boshqa manzildan yuborishga yo'l qo'ymaydi
        }
        int port = s.port() <= 0 || s.port() > 65535 ? 587 : s.port();
        Security security = s.security() == null ? Security.STARTTLS : s.security();
        return new Settings(s.enabled(), host, port, security, username, password, fromName, fromAddress, s.source());
    }

    static JavaMailSenderImpl build(Settings s) {
        JavaMailSenderImpl m = new JavaMailSenderImpl();
        m.setHost(s.host());
        m.setPort(s.port());
        boolean auth = notBlank(s.username());
        if (auth) {
            m.setUsername(s.username());
            m.setPassword(s.password());
        }
        m.setDefaultEncoding("UTF-8");
        Properties p = m.getJavaMailProperties();
        p.setProperty("mail.transport.protocol", "smtp");
        p.setProperty("mail.smtp.auth", String.valueOf(auth));
        p.setProperty("mail.smtp.starttls.enable", String.valueOf(s.security() == Security.STARTTLS));
        p.setProperty("mail.smtp.starttls.required", String.valueOf(s.security() == Security.STARTTLS));
        p.setProperty("mail.smtp.ssl.enable", String.valueOf(s.security() == Security.SSL));
        p.setProperty("mail.smtp.connectiontimeout", "10000");
        p.setProperty("mail.smtp.timeout", "15000");
        p.setProperty("mail.smtp.writetimeout", "15000");
        return m;
    }

    static String[] parseFrom(String from) {
        if (!notBlank(from)) return new String[]{"BaxaMed klinikasi", ""};
        Matcher m = FROM.matcher(from);
        if (m.matches()) return new String[]{m.group(1).strip(), m.group(2).strip()};
        return new String[]{"BaxaMed klinikasi", from.strip()};
    }

    private static Security parseSecurity(String s) {
        try {
            return s == null ? Security.STARTTLS : Security.valueOf(s);
        } catch (IllegalArgumentException e) {
            return Security.STARTTLS;
        }
    }

    private static int parsePort(String value, int fallback) {
        try {
            return value == null || value.isBlank() ? fallback : Integer.parseInt(value.trim());
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    private static String trim(String s) {
        return s == null ? "" : s.strip();
    }

    static boolean notBlank(String s) {
        return s != null && !s.isBlank();
    }
}
