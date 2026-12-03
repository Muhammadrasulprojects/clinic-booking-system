package uz.klinika.audit;

import uz.klinika.common.I18n;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Jurnal yozuvining "tafsilot" matni o'zbekcha saqlanadi (masalan, "qabul #12, summa 150000.00").
 * Ko'rsatishda u so'rov tiliga o'giriladi: avval to'liq xabar (messages.json), keyin ma'lum bo'laklar.
 */
final class AuditText {

    private AuditText() {
    }

    /** Uzunroq bo'laklar oldin (biri ikkinchisining ichida bo'lsa ham to'g'ri almashsin). */
    private static final Map<String, String[]> PARTS = new LinkedHashMap<>();

    static {
        put("boshlang'ich naqd ", "начальная наличность ", "opening cash ");
        put("natijalar tuzatildi", "результаты исправлены", "results corrected");
        put("Qolgan zaxira kodlar: ", "Осталось резервных кодов: ", "Backup codes left: ");
        put("Tibbiy ko'chirma: ", "Медицинская выписка: ", "Medical summary: ");
        put(", narx hammaga: ", ", цена для всех: ", ", price for all: ");
        put(" ta shifokor", " врач(ей)", " doctor(s)");
        put("oila a'zosi #", "член семьи #", "family member #");
        put("Ish jadvali", "График работы", "Work schedule");
        put(", sanalgan ", ", посчитано ", ", counted ");
        put(", chegirma ", ", скидка ", ", discount ");
        put(", shifokor #", ", врач #", ", doctor #");
        put(" tashrif, ", " визит(ов), ", " visit(s), ");
        put(" yopildi (", " закрыто (", " closed (");
        put(", qabul #", ", приём #", ", appointment #");
        put(", summa ", ", сумма ", ", amount ");
        put(", farq ", ", разница ", ", difference ");
        put("kutilgan ", "ожидалось ", "expected ");
        put("so'rov #", "запрос #", "request #");
        put("bemor #", "пациент #", "patient #");
        put("qabul #", "приём #", "appointment #");
        put("Seans #", "Сеанс #", "Session #");
        put(" fayl", " файл(ов)", " file(s)");
        put("baho ", "оценка ", "rating ");
    }

    private static void put(String uz, String ru, String en) {
        PARTS.put(uz, new String[]{ru, en});
    }

    static String translate(String details, String lang) {
        if (details == null || details.isBlank() || "uz".equals(I18n.safe(lang))) return details;
        String whole = I18n.tr(details, lang);
        if (!whole.equals(details)) return whole;
        int idx = "ru".equals(lang) ? 0 : 1;
        String out = details;
        for (var e : PARTS.entrySet()) {
            out = out.replace(e.getKey(), e.getValue()[idx]);
        }
        return out;
    }
}
