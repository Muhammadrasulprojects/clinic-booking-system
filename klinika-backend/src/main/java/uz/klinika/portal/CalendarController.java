package uz.klinika.portal;

import lombok.RequiredArgsConstructor;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import uz.klinika.security.CurrentUser;

import java.nio.charset.StandardCharsets;

@RestController
@RequiredArgsConstructor
public class CalendarController {

    private static final MediaType CALENDAR = new MediaType("text", "calendar", StandardCharsets.UTF_8);

    private final CalendarService calendarService;

    /** Bemor: bitta qabulni kalendarga qo'shish uchun .ics fayl. */
    @GetMapping("/api/appointments/{id}/calendar.ics")
    public ResponseEntity<byte[]> appointment(@AuthenticationPrincipal CurrentUser current, @PathVariable Long id) {
        return ics(calendarService.appointmentIcs(current.id(), id), "baxamed-qabul-" + id + ".ics", true);
    }

    @GetMapping("/api/me/calendar")
    public CalendarService.Subscription subscription(@AuthenticationPrincipal CurrentUser current) {
        return calendarService.subscription(current.id());
    }

    @PostMapping("/api/me/calendar")
    public CalendarService.Subscription regenerate(@AuthenticationPrincipal CurrentUser current) {
        return calendarService.regenerate(current.id());
    }

    @DeleteMapping("/api/me/calendar")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void disable(@AuthenticationPrincipal CurrentUser current) {
        calendarService.disable(current.id());
    }

    /** Ochiq (kalendar ilovalari token yubora olmaydi): manzildagi maxfiy kalit bilan himoyalangan. */
    @GetMapping("/api/calendar/{token}.ics")
    public ResponseEntity<byte[]> feed(@PathVariable String token) {
        return ics(calendarService.feed(token), "baxamed.ics", false);
    }

    private static ResponseEntity<byte[]> ics(String body, String fileName, boolean attachment) {
        return ResponseEntity.ok()
                .contentType(CALENDAR)
                .header(HttpHeaders.CONTENT_DISPOSITION, (attachment ? ContentDisposition.attachment()
                        : ContentDisposition.inline()).filename(fileName).build().toString())
                .header(HttpHeaders.CACHE_CONTROL, "no-store")
                .body(body.getBytes(StandardCharsets.UTF_8));
    }
}
