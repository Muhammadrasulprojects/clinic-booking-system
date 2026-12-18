package uz.klinika.queue;

import uz.klinika.common.World;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import uz.klinika.appointment.AppointmentResponse;
import uz.klinika.security.CurrentUser;

import java.util.List;

@RestController
@RequiredArgsConstructor
public class QueueController {

    private final QueueService queueService;
    private final World world;
    private final QueueBroadcaster broadcaster;

    /** Ochiq: navbatning joriy holati. */
    @GetMapping("/api/queue/board")
    public QueueBoard board() {
        return queueService.board(world.demo());
    }

    /** Ochiq: shifokorlar bo'yicha bugungi navbat va taxminiy kutish vaqti. */
    @GetMapping("/api/queue/waits")
    public List<DoctorWait> waits() {
        return queueService.waits(world.demo());
    }

    /** Ochiq: jonli oqim. Brauzerda: new EventSource('/api/queue/stream'). */
    @GetMapping(value = "/api/queue/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter stream(jakarta.servlet.http.HttpServletResponse response) {
        // 16.9: Cloudflare va boshqa proksilar oqimni siqmasin va bufferlamasin (aks holda ekran kechikib yangilanadi)
        response.setHeader("Cache-Control", "no-cache, no-transform");
        response.setHeader("X-Accel-Buffering", "no");
        boolean demo = world.demo();
        return broadcaster.subscribe(queueService.board(demo), demo);
    }

    /** Registrator: bemor keldi. */
    @PatchMapping("/api/reception/appointments/{id}/check-in")
    public AppointmentResponse checkIn(@PathVariable Long id) {
        return queueService.checkIn(id);
    }

    /** Shifokor: bemorni chaqirish. */
    @PatchMapping("/api/doctor/appointments/{id}/call")
    public AppointmentResponse call(@AuthenticationPrincipal CurrentUser current, @PathVariable Long id) {
        return queueService.call(current.id(), id);
    }
}
