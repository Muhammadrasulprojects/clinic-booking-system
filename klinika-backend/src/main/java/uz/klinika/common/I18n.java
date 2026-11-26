package uz.klinika.common;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Uch tilli matnlar: o'zbek (asosiy), rus, ingliz.
 *
 * Kodda xabarlar o'zbekcha yoziladi (throw new BadRequestException("Hisob topilmadi")). Foydalanuvchiga
 * yuborishdan oldin GlobalExceptionHandler ularni so'rov tiliga (Accept-Language) shu lug'at orqali o'giradi:
 * resources/i18n/messages.json. Xabar ichida o'zgaruvchi qism bo'lsa ("Partiyada faqat 5 qolgan"), lug'atdagi
 * "Partiyada faqat {} qolgan" shabloni bo'yicha topiladi va qiymat tarjimaga qo'yiladi.
 * Lug'atda yo'q xabar o'zbekcha qaytadi: hech qachon bo'sh yoki kalit ko'rinishida chiqmaydi.
 */
@Slf4j
public final class I18n {

    public static final Set<String> LANGS = Set.of("uz", "ru", "en");

    private record Template(Pattern pattern, Map<String, String> translations, int literalLength) {
    }

    private static final Map<String, Map<String, String>> EXACT = new HashMap<>();
    private static final List<Template> TEMPLATES = new ArrayList<>();

    static {
        try (InputStream in = I18n.class.getResourceAsStream("/i18n/messages.json")) {
            if (in != null) {
                Map<String, Map<String, String>> all = new ObjectMapper().readValue(in, new TypeReference<>() {
                });
                all.forEach((uz, tr) -> {
                    if (uz.contains("{}")) {
                        TEMPLATES.add(new Template(toPattern(uz), tr, uz.replace("{}", "").length()));
                    } else {
                        EXACT.put(uz, tr);
                    }
                });
                // Uzunroq (aniqroq) shablon birinchi tekshiriladi
                TEMPLATES.sort(Comparator.comparingInt(Template::literalLength).reversed());
            }
        } catch (Exception e) {
            log.warn("i18n/messages.json o'qilmadi: {}", e.getMessage());
        }
    }

    private I18n() {
    }

    private static Pattern toPattern(String template) {
        StringBuilder re = new StringBuilder("^");
        String[] parts = template.split("\\{}", -1);
        for (int i = 0; i < parts.length; i++) {
            re.append(Pattern.quote(parts[i]));
            if (i < parts.length - 1) re.append("(.+?)");
        }
        return Pattern.compile(re.append("$").toString(), Pattern.DOTALL);
    }

    /** Joriy HTTP so'rov tili: Accept-Language'dagi birinchi mos til (uz/ru/en), bo'lmasa "uz". */
    public static String lang() {
        if (RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attrs) {
            return fromHeader(attrs.getRequest());
        }
        return "uz";
    }

    public static String fromHeader(HttpServletRequest request) {
        return normalize(request.getHeader("Accept-Language"));
    }

    /** "ru-RU,ru;q=0.9" -> "ru"; noma'lum til -> "uz". */
    public static String normalize(String header) {
        if (header == null || header.isBlank()) return "uz";
        for (String part : header.split(",")) {
            String code = part.split(";")[0].trim().toLowerCase(Locale.ROOT);
            if (code.length() >= 2) code = code.substring(0, 2);
            if (LANGS.contains(code)) return code;
        }
        return "uz";
    }

    /** Foydalanuvchi saqlagan til (users.lang) uchun: null yoki noma'lum bo'lsa "uz". */
    public static String safe(String lang) {
        return lang != null && LANGS.contains(lang) ? lang : "uz";
    }

    /** Joriy so'rov tiliga tarjima. */
    public static String tr(String message) {
        return tr(message, lang());
    }

    public static String tr(String message, String lang) {
        if (message == null || "uz".equals(lang) || !LANGS.contains(lang)) return message;
        Map<String, String> exact = EXACT.get(message);
        if (exact != null && exact.get(lang) != null) return exact.get(lang);
        for (Template t : TEMPLATES) {
            Matcher m = t.pattern().matcher(message);
            if (!m.matches()) continue;
            String target = t.translations().get(lang);
            if (target == null) return message;
            List<String> values = new ArrayList<>();
            for (int i = 1; i <= m.groupCount(); i++) {
                String v = m.group(i);
                Map<String, String> word = EXACT.get(v);
                values.add(word != null && word.get(lang) != null ? word.get(lang) : v);
            }
            return capitalize(fill(target, values));
        }
        return message;
    }

    /** Uch tildan birini tanlash: pick(lang, "Salom", "Привет", "Hello"). */
    public static String pick(String lang, String uz, String ru, String en) {
        return switch (safe(lang)) {
            case "ru" -> ru;
            case "en" -> en;
            default -> uz;
        };
    }

    static String fill(String target, List<String> values) {
        String out = target;
        for (int i = 0; i < values.size(); i++) out = out.replace("{" + i + "}", values.get(i));
        int next = 0;
        StringBuilder sb = new StringBuilder();
        int idx;
        while ((idx = out.indexOf("{}")) >= 0) {
            sb.append(out, 0, idx).append(next < values.size() ? values.get(next++) : "");
            out = out.substring(idx + 2);
        }
        return sb.append(out).toString();
    }

    private static String capitalize(String s) {
        return s.isEmpty() ? s : Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }
}
