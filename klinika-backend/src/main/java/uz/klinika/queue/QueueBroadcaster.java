package uz.klinika.queue;

import lombok.extern.slf4j.Slf4j;
import org.springframework.http.MediaType;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Ochiq turgan navbat ekranlariga yangilanishlarni yuboradi (Server-Sent Events).
 * Brauzer bitta ulanishni ochiq ushlab turadi, server o'zgarish bo'lganda o'zi xabar yuboradi:
 * ekran har soniyada serverdan so'rab turishi shart emas.
 * Ulanishlar xotirada saqlanadi, shuning uchun bitta server nusxasi uchun mos
 * (bir nechta bo'lsa, Redis pub/sub kerak bo'ladi).
 */
@Slf4j
@Component
public class QueueBroadcaster {

    private static final long TIMEOUT_MS = 30 * 60 * 1000L; // 30 daqiqadan keyin brauzer o'zi qayta ulanadi

    private final List<SseEmitter> emitters = new CopyOnWriteArrayList<>();
    /** Demo akkauntlar ochgan ekranlar: ularga demo navbat yuboriladi. */
    private final java.util.Set<SseEmitter> demoEmitters = java.util.concurrent.ConcurrentHashMap.newKeySet();

    public SseEmitter subscribe(QueueBoard current, boolean demo) {
        SseEmitter emitter = new SseEmitter(TIMEOUT_MS);
        emitters.add(emitter);
        if (demo) demoEmitters.add(emitter);
        emitter.onCompletion(() -> remove(emitter));
        emitter.onTimeout(() -> {
            remove(emitter);
            emitter.complete();
        });
        emitter.onError(e -> remove(emitter));
        send(emitter, current); // ulangan zahoti joriy holat
        return emitter;
    }

    public void broadcast(QueueBoard real, QueueBoard demo) {
        emitters.forEach(emitter -> send(emitter, demoEmitters.contains(emitter) ? demo : real));
    }

    private void remove(SseEmitter emitter) {
        emitters.remove(emitter);
        demoEmitters.remove(emitter);
    }

    /** Proksi va brauzerlar jim turgan ulanishni uzib qo'ymasligi uchun. Uzilgan ulanishlar ham shu yerda tozalanadi. */
    @Scheduled(fixedRate = 25_000)
    public void heartbeat() {
        for (SseEmitter emitter : emitters) {
            try {
                emitter.send(SseEmitter.event().comment("ping"));
            } catch (Exception e) {
                remove(emitter);
            }
        }
    }

    private void send(SseEmitter emitter, QueueBoard board) {
        try {
            emitter.send(SseEmitter.event().name("queue").data(board, MediaType.APPLICATION_JSON));
        } catch (Exception e) {
            remove(emitter); // ekran yopilgan
        }
    }
}
