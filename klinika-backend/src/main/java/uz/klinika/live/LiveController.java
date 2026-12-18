package uz.klinika.live;

import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import uz.klinika.security.CurrentUser;

@RestController
@RequiredArgsConstructor
public class LiveController {

    private final LiveHub hub;

    /**
     * Kirgan foydalanuvchi uchun jonli oqim. Token sarlavhada keladi (Authorization), shuning uchun brauzer
     * EventSource emas, fetch() orqali o'qiydi (frontend: src/live/live.js).
     */
    @GetMapping(value = "/api/live/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter stream(@AuthenticationPrincipal CurrentUser current, jakarta.servlet.http.HttpServletResponse response) {
        response.setHeader("Cache-Control", "no-cache, no-transform"); // 16.9: proksilar oqimni siqmasin/bufferlamasin
        response.setHeader("X-Accel-Buffering", "no");
        return hub.subscribe(current.id(), current.role());
    }
}
