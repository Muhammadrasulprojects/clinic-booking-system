package uz.klinika.portal;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * iCalendar (.ics, RFC 5545) fayl yozuvchisi. Vaqtlar UTC'da yoziladi (oxirida Z): Google, Apple va Outlook
 * kalendarlari ularni telefonning o'z vaqt zonasiga to'g'ri o'giradi, VTIMEZONE bloki kerak bo'lmaydi.
 */
final class Ics {

    private static final DateTimeFormatter UTC = DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss'Z'").withZone(ZoneOffset.UTC);

    record Event(String uid, Instant start, Instant end, String summary, String description, String location,
                 boolean cancelled, int alarmMinutes) {
    }

    private Ics() {
    }

    static String calendar(String name, List<Event> events, Instant now) {
        StringBuilder sb = new StringBuilder();
        line(sb, "BEGIN:VCALENDAR");
        line(sb, "VERSION:2.0");
        line(sb, "PRODID:-//BaxaMed//Klinika//UZ");
        line(sb, "CALSCALE:GREGORIAN");
        line(sb, "METHOD:PUBLISH");
        line(sb, "X-WR-CALNAME:" + escape(name));
        line(sb, "REFRESH-INTERVAL;VALUE=DURATION:PT1H");   // obuna: soatiga bir yangilansin
        line(sb, "X-PUBLISHED-TTL:PT1H");
        for (Event e : events) {
            line(sb, "BEGIN:VEVENT");
            line(sb, "UID:" + e.uid());
            line(sb, "DTSTAMP:" + UTC.format(now));
            line(sb, "DTSTART:" + UTC.format(e.start()));
            line(sb, "DTEND:" + UTC.format(e.end()));
            line(sb, "SUMMARY:" + escape(e.summary()));
            if (e.description() != null) line(sb, "DESCRIPTION:" + escape(e.description()));
            if (e.location() != null) line(sb, "LOCATION:" + escape(e.location()));
            line(sb, "STATUS:" + (e.cancelled() ? "CANCELLED" : "CONFIRMED"));
            line(sb, "TRANSP:OPAQUE");
            if (!e.cancelled() && e.alarmMinutes() > 0) {
                line(sb, "BEGIN:VALARM");
                line(sb, "ACTION:DISPLAY");
                line(sb, "DESCRIPTION:" + escape(e.summary()));
                line(sb, "TRIGGER:-PT" + e.alarmMinutes() + "M");
                line(sb, "END:VALARM");
            }
            line(sb, "END:VEVENT");
        }
        line(sb, "END:VCALENDAR");
        return sb.toString();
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
