package uz.klinika.portal;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class IcsTest {

    @Test
    void writesValidEscapedAndFoldedCalendar() {
        Ics.Event e = new Ics.Event("appointment-5@baxamed.uz", Instant.parse("2026-11-25T05:00:00Z"),
                Instant.parse("2026-11-25T05:30:00Z"), "Приём: Кардиолог", "Xizmat: EKG; konsultatsiya, birinchi\n"
                + "Juda uzun izoh ".repeat(10), "BaxaMed, 204", false, 120);
        String ics = Ics.calendar("BaxaMed", List.of(e), Instant.parse("2026-11-24T10:00:00Z"));

        assertThat(ics).startsWith("BEGIN:VCALENDAR\r\n").endsWith("END:VCALENDAR\r\n");
        assertThat(ics).contains("DTSTART:20261125T050000Z", "UID:appointment-5@baxamed.uz", "TRIGGER:-PT2H",
                "EKG\\; konsultatsiya\\, birinchi\\n", "LOCATION:BaxaMed\\, 204");
        // RFC 5545: har bir qator 75 baytdan oshmaydi
        assertThat(Arrays.stream(ics.split("\r\n")).mapToInt(l -> l.getBytes(StandardCharsets.UTF_8).length).max().orElse(0))
                .isLessThanOrEqualTo(75);
    }

    @Test
    void cancelledEventHasNoAlarm() {
        Ics.Event e = new Ics.Event("x", Instant.EPOCH, Instant.EPOCH.plusSeconds(60), "A", null, null, true, 120);
        String ics = Ics.calendar("B", List.of(e), Instant.EPOCH);
        assertThat(ics).contains("STATUS:CANCELLED").doesNotContain("VALARM");
    }

    @Test
    void writesDurationsAndCalendarMeta() {
        assertThat(Ics.duration(1440)).isEqualTo("P1D");
        assertThat(Ics.duration(120)).isEqualTo("PT2H");
        assertThat(Ics.duration(90)).isEqualTo("PT1H30M");
        assertThat(Ics.duration(15)).isEqualTo("PT15M");
        Ics.Event e = new Ics.Event("y", Instant.EPOCH, Instant.EPOCH.plusSeconds(60), "A", "B", "C",
                "https://baxamed.uz/my/appointments", "TENTATIVE", List.of(1440, 120), "Tibbiy qabul", null);
        String ics = Ics.calendar(new Ics.Meta("BaxaMed", "Tavsif"), List.of(e), Instant.EPOCH);
        assertThat(ics).contains("X-WR-CALDESC:Tavsif", "STATUS:TENTATIVE", "TRIGGER:-P1D", "TRIGGER:-PT2H",
                "URL;VALUE=URI:https://baxamed.uz/my/appointments", "X-WR-TIMEZONE:Asia/Tashkent");
    }

    @Test
    void shortensNamesForDoctorFeed() {
        assertThat(CalendarService.shortName("Aliyev Valijon Karimovich")).isEqualTo("Aliyev V.");
        assertThat(CalendarService.shortName("Madina")).isEqualTo("Madina");
    }
}
