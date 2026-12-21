package uz.klinika.common;

import java.util.Set;

/**
 * O'zbekiston telefon raqami (16.13): qat'iy tekshiruv va bazada yagona ko'rinish "+998 90 123 45 67".
 * Qabul qilinadi: "+998 90 123 45 67", "998901234567", "90 123-45-67" (9 raqam: +998 o'zi qo'shiladi).
 * Rad etiladi: noma'lum operator yoki hudud kodi, harflar, ortiqcha yoki kam raqam, "000 00 00" kabi soxta raqamlar.
 */
public final class Phones {

    /** Raqam noto'g'ri bo'lganda maydon ostida chiqadigan xabar. */
    public static final String INVALID = "Telefon raqam noto'g'ri. Namuna: +998 90 123 45 67";

    /** +998 dan keyingi 2 raqam: mobil operatorlar (20, 33, 50, 55, 77, 88, 9x) va hudud kodlari (6x, 7x). */
    private static final Set<String> CODES = Set.of(
            "20", "33", "50", "55", "77", "88", "90", "91", "93", "94", "95", "97", "98", "99",
            "61", "62", "65", "66", "67", "69", "70", "71", "72", "73", "74", "75", "76", "78", "79");

    private Phones() {
    }

    /** 12 raqamli "998XXXXXXXXX" yoki null (raqam noto'g'ri bo'lsa). */
    public static String digits(String raw) {
        if (raw == null) {
            return null;
        }
        String s = raw.trim();
        if (!s.matches("\\+?[0-9 ()\\-]{9,24}")) {
            return null; // harf, nuqta va boshqa belgilar yo'q; "+" faqat boshida
        }
        String d = s.replaceAll("\\D", "");
        if (d.length() == 9) {
            d = "998" + d;
        }
        if (d.length() != 12 || !d.startsWith("998") || !CODES.contains(d.substring(3, 5))) {
            return null;
        }
        String subscriber = d.substring(5);
        if (subscriber.chars().distinct().count() == 1) {
            return null; // "000 00 00", "111 11 11" \u2014 haqiqiy raqam emas
        }
        return d;
    }

    public static boolean valid(String raw) {
        return digits(raw) != null;
    }

    /** "998901234567" \u2192 "+998 90 123 45 67". */
    public static String pretty(String digits) {
        return "+998 " + digits.substring(3, 5) + " " + digits.substring(5, 8) + " "
                + digits.substring(8, 10) + " " + digits.substring(10, 12);
    }

    /**
     * Bazaga yoziladigan ko'rinish. Bo'sh qiymat: {@code required} bo'lsa xato, aks holda null.
     * Noto'g'ri raqam har doim {@link FieldException} (forma xabarni telefon maydoni ostida ko'rsatadi).
     */
    public static String normalize(String raw, String field, boolean required) {
        if (raw == null || raw.isBlank()) {
            if (required) {
                throw new FieldException(field, "Telefon kiritilmagan");
            }
            return null;
        }
        String d = digits(raw);
        if (d == null) {
            throw new FieldException(field, INVALID);
        }
        return pretty(d);
    }
}
