package uz.klinika.common;

import java.util.regex.Pattern;

/**
 * Bemor ismi (16.13): kamida ism va familiya, faqat harflar (lotin yoki kirill), tutuq belgisi va chiziqcha.
 * "Ali", "X", "123" yoki "a@b" qabul qilinmaydi. Ortiqcha bo'shliqlar olib tashlanadi.
 */
public final class PersonNames {

    public static final String INVALID = "Ism va familiyani to'liq yozing (faqat harflar)";

    /** Har so'z: kamida 2 belgi, harf bilan boshlanadi; so'zlar orasida bitta bo'shliq; kamida 2 so'z. */
    private static final Pattern NAME = Pattern.compile(
            "^\\p{L}[\\p{L}'\u2018\u2019\u02bb\u02bc`\\-]+( \\p{L}[\\p{L}'\u2018\u2019\u02bb\u02bc`\\-]+)+$");

    private PersonNames() {
    }

    public static String clean(String raw) {
        return raw == null ? "" : raw.trim().replaceAll("\\s+", " ");
    }

    public static boolean valid(String raw) {
        String s = clean(raw);
        return s.length() <= 150 && NAME.matcher(s).matches();
    }

    /** Toza ism yoki {@link FieldException}. */
    public static String normalize(String raw, String field) {
        if (!valid(raw)) {
            throw new FieldException(field, INVALID);
        }
        return clean(raw);
    }
}
