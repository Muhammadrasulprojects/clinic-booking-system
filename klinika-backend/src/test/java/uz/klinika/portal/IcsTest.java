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
        assertThat(ics).contains("DTSTART:20261125T050000Z", "UID:appointment-5@baxamed.uz", "TRIGGER:-PT120M",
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
    void shortensNamesForDoctorFeed() {
        assertThat(CalendarService.shortName("Aliyev Valijon Karimovich")).isEqualTo("Aliyev V.");
        assertThat(CalendarService.shortName("Madina")).isEqualTo("Madina");
    }
}
