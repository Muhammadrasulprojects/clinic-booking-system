package uz.klinika.portal;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * iCalendar (.ics, RFC 5545 / 7986) fayl yozuvchisi. Vaqtlar UTC'da yoziladi (oxirida Z): Google, Apple va Outlook
 * kalendarlari ularni telefonning o'z vaqt zonasiga to'g'ri o'giradi, VTIMEZONE bloki kerak bo'lmaydi.
 */
final class Ics {

    private static final DateTimeFormatter UTC = DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss'Z'").withZone(ZoneOffset.UTC);

    /**
     * Bitta voqea. status: CONFIRMED (tasdiqlangan), TENTATIVE (kutilmoqda), CANCELLED.
     * alarms: necha daqiqa oldin eslatish (masalan 1440 = bir kun, 120 = ikki soat).
     */
    record Event(String uid, Instant start, Instant end, String summary, String description, String location,
                 String url, String status, List<Integer> alarms, String category, Instant modified) {
        Event(String uid, Instant start, Instant end, String summary, String description, String location,
              boolean cancelled, int alarmMinutes) {
            this(uid, start, end, summary, description, location, null, cancelled ? "CANCELLED" : "CONFIRMED",
                    alarmMinutes > 0 ? List.of(alarmMinutes) : List.of(), null, null);
        }
    }

    /** Kalendarning o'zi: nomi, tavsifi va rangi (Google/Apple ro'yxatida shunday ko'rinadi). */
    record Meta(String name, String description) {
    }

    private Ics() {
    }

    static String calendar(String name, List<Event> events, Instant now) {
        return calendar(new Meta(name, null), events, now);
    }

    static String calendar(Meta meta, List<Event> events, Instant now) {
        StringBuilder sb = new StringBuilder();
        line(sb, "BEGIN:VCALENDAR");
        line(sb, "VERSION:2.0");
        line(sb, "PRODID:-//BaxaMed//Klinika//UZ");
        line(sb, "CALSCALE:GREGORIAN");
        line(sb, "METHOD:PUBLISH");
        line(sb, "NAME:" + escape(meta.name()));
        line(sb, "X-WR-CALNAME:" + escape(meta.name()));
        if (meta.description() != null) {
            line(sb, "DESCRIPTION:" + escape(meta.description()));
            line(sb, "X-WR-CALDESC:" + escape(meta.description()));
        }
        line(sb, "X-WR-TIMEZONE:Asia/Tashkent");
        line(sb, "COLOR:seagreen");                       // RFC 7986 (CSS rang nomi)
        line(sb, "X-APPLE-CALENDAR-COLOR:#1F6B5C");      // Apple: klinika yashil rangi
        line(sb, "REFRESH-INTERVAL;VALUE=DURATION:PT1H");   // obuna: soatiga bir yangilansin
        line(sb, "X-PUBLISHED-TTL:PT1H");
        for (Event e : events) {
            line(sb, "BEGIN:VEVENT");
            line(sb, "UID:" + e.uid());
            line(sb, "DTSTAMP:" + UTC.format(now));
            if (e.modified() != null) line(sb, "LAST-MODIFIED:" + UTC.format(e.modified()));
            line(sb, "DTSTART:" + UTC.format(e.start()));
            line(sb, "DTEND:" + UTC.format(e.end()));
            line(sb, "SUMMARY:" + escape(e.summary()));
            if (e.description() != null) line(sb, "DESCRIPTION:" + escape(e.description()));
            if (e.location() != null) line(sb, "LOCATION:" + escape(e.location()));
            if (e.url() != null) line(sb, "URL;VALUE=URI:" + e.url());
            if (e.category() != null) line(sb, "CATEGORIES:" + escape(e.category()));
            line(sb, "STATUS:" + e.status());
            line(sb, "CLASS:PRIVATE");
            line(sb, "TRANSP:" + ("CANCELLED".equals(e.status()) ? "TRANSPARENT" : "OPAQUE"));
            if (!"CANCELLED".equals(e.status())) {
                for (int minutes : e.alarms()) {
                    line(sb, "BEGIN:VALARM");
                    line(sb, "ACTION:DISPLAY");
                    line(sb, "DESCRIPTION:" + escape(e.summary()));
                    line(sb, "TRIGGER:-" + duration(minutes));
                    line(sb, "END:VALARM");
                }
            }
            line(sb, "END:VEVENT");
        }
        line(sb, "END:VCALENDAR");
        return sb.toString();
    }

    /** 1440 -> P1D, 120 -> PT2H, 90 -> PT1H30M, 15 -> PT15M */
    static String duration(int minutes) {
        if (minutes % 1440 == 0) return "P" + minutes / 1440 + "D";
        int h = minutes / 60;
        int m = minutes % 60;
        return "PT" + (h > 0 ? h + "H" : "") + (m > 0 ? m + "M" : "");
    }

    static String escape(String text) {
        return text.replace("\\", "\\\\").replace(";", "\\;").replace(",", "\\,")
                .replace("\r\n", "\\n").replace("\n", "\\n");
    }

    /** Qator 75 baytdan oshsa, keyingi qatorga bo'sh joy bilan davom ettiriladi (UTF-8 harflari bo'linmaydi). */
    static void line(StringBuilder sb, String text) {
        int bytes = 0;
        for (int i = 0; i < text.length(); ) {
            int cp = text.codePointAt(i);
            int len = new String(Character.toChars(cp)).getBytes(StandardCharsets.UTF_8).length;
            if (bytes + len > 75) {
                sb.append("\r\n ");
                bytes = 1;
            }
            sb.appendCodePoint(cp);
            bytes += len;
            i += Character.charCount(cp);
        }
        sb.append("\r\n");
    }
}
