package uz.klinika.notification;

import org.springframework.mail.MailSendException;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Pochta serveri xatosini oddiy tilga o'giradi (16.9). Masalan, Gmail "535-5.7.8 Username and Password not accepted"
 * desa, admin "16 belgili ilova paroli kerak" degan aniq maslahatni ko'radi.
 *
 * category barqaror (AUTH, CONNECT, ...): xatolar jurnalida bir xil sababli xatolar bitta yozuv bo'ladi,
 * server xabaridagi har safar o'zgaradigan raqamlar yozuvlarni ko'paytirmaydi.
 */
public final class MailErrors {

    public record Diagnosis(String category, String message, String raw) {
    }

    private MailErrors() {
    }

    public static Diagnosis explain(Throwable ex, MailSettingsService.Settings s) {
        List<Throwable> chain = chain(ex);
        String raw = describe(chain);
        String low = raw.toLowerCase(Locale.ROOT);
        String where = s.host() + ":" + s.port();

        if (has(chain, "UnknownHostException")) {
            return new Diagnosis("HOST",
                    "Pochta serveri topilmadi: " + s.host() + ". Server nomini tekshiring (masalan, smtp.gmail.com)", raw);
        }
        if (has(chain, "AuthenticationFailedException") || has(chain, "MailAuthenticationException")
                || low.contains("535") || low.contains("534-5.7") || low.contains("username and password not accepted")
                || low.contains("authentication failed") || low.contains("invalid credentials")
                || low.contains("application-specific password")) {
            return new Diagnosis("AUTH", gmail(s)
                    ? "Gmail login yoki parolni qabul qilmadi. Oddiy parol emas, 16 belgili ilova paroli kerak (Google hisobida 2 bosqichli tekshiruv yoqilgan bo'lishi shart)"
                    : "Pochta serveri login yoki parolni qabul qilmadi. Login (to'liq email) va parolni tekshiring", raw);
        }
        if (low.contains("must issue a starttls") || low.contains("starttls is required") || low.contains("530 5.7.0")) {
            return new Diagnosis("TLS", "Server shifrlashni talab qilyapti: shifrlash turini STARTTLS qiling", raw);
        }
        if (has(chain, "SSLHandshakeException") || has(chain, "SSLException") || low.contains("unrecognized ssl message")
                || low.contains("could not convert socket to tls") || low.contains("plaintext connection")) {
            return new Diagnosis("TLS", "Shifrlash turi port bilan mos emas: 587 portda STARTTLS, 465 portda SSL tanlang", raw);
        }
        if (has(chain, "ConnectException") || has(chain, "SocketTimeoutException") || has(chain, "MailConnectException")
                || has(chain, "NoRouteToHostException") || low.contains("connection refused") || low.contains("timed out")
                || low.contains("couldn't connect to host") || low.contains("connection failed")) {
            return new Diagnosis("CONNECT",
                    "Pochta serveriga ulanib bo'lmadi (" + where + "). Internet, server nomi va portni tekshiring; 587 ishlamasa, 465 (SSL) ni sinab ko'ring", raw);
        }
        if (low.contains("sender address rejected") || low.contains("not owned") || low.contains("553")
                || low.contains("from address") || low.contains("sender is not") || low.contains("5.7.1 sender")) {
            return new Diagnosis("SENDER",
                    "Server jo'natuvchi manzilni rad etdi. \"Kimdan\" manzili login emailingiz bilan bir xil bo'lsin", raw);
        }
        if (low.contains("invalid addresses") || low.contains("recipient") || low.contains("5.1.1") || low.contains("550")) {
            return new Diagnosis("RECIPIENT", "Qabul qiluvchi manzil rad etildi. Email to'g'ri yozilganini tekshiring", raw);
        }
        return new Diagnosis("OTHER", "Xat yuborilmadi: pochta serveri xato qaytardi. Tafsilotni pastda ko'ring", raw);
    }

    static boolean gmail(MailSettingsService.Settings s) {
        String h = s.host() == null ? "" : s.host().toLowerCase(Locale.ROOT);
        return h.contains("gmail") || h.contains("googlemail");
    }

    /** Sabablar zanjiri: getCause() va Spring'ning MailSendException ichidagi har bir xat xatosi. */
    private static List<Throwable> chain(Throwable ex) {
        List<Throwable> out = new ArrayList<>();
        Map<Throwable, Boolean> seen = new IdentityHashMap<>();
        List<Throwable> todo = new ArrayList<>();
        todo.add(ex);
        while (!todo.isEmpty() && out.size() < 20) {
            Throwable t = todo.remove(0);
            if (t == null || seen.put(t, Boolean.TRUE) != null) continue;
            out.add(t);
            if (t instanceof MailSendException mse) {
                for (Exception e : mse.getMessageExceptions()) todo.add(e);
            }
            todo.add(t.getCause());
        }
        return out;
    }

    private static boolean has(List<Throwable> chain, String simpleName) {
        for (Throwable t : chain) {
            for (Class<?> c = t.getClass(); c != null && c != Object.class; c = c.getSuperclass()) {
                if (c.getSimpleName().equals(simpleName)) return true;
            }
        }
        return false;
    }

    private static String describe(List<Throwable> chain) {
        StringBuilder sb = new StringBuilder();
        for (Throwable t : chain) {
            String part = t.getClass().getSimpleName() + (t.getMessage() == null ? "" : ": " + t.getMessage().strip());
            if (sb.indexOf(part) >= 0) continue;
            if (!sb.isEmpty()) sb.append("  <-  ");
            sb.append(part);
            if (sb.length() > 1500) break;
        }
        return sb.length() > 1500 ? sb.substring(0, 1500) : sb.toString();
    }
}
