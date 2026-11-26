package uz.klinika.live;

import jakarta.annotation.PreDestroy;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.MediaType;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import uz.klinika.user.Role;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Kirgan foydalanuvchilarning ochiq sahifalariga jonli xabarlar (Server-Sent Events).
 *
 * Nega WebSocket emas: oqim bir tomonlama (server → brauzer), SSE oddiy HTTP ustida ishlaydi, proksi va
 * nginx orqali muammosiz o'tadi, uzilsa brauzer qayta ulanadi; xodim amallari odatdagi REST so'rovlari bilan qoladi.
 *
 * Ulanishlar xotirada: bitta backend nusxasi uchun mos. Bir nechta nusxa bo'lsa, publish() Redis pub/sub orqali
 * tarqatilishi kerak (bu klinika hajmida hozircha kerak emas).
 */
@Slf4j
@Component
public class LiveHub {

    static final long TIMEOUT_MS = 30 * 60 * 1000L;   // 30 daqiqadan keyin brauzer yangi token bilan qayta ulanadi
    static final int MAX_PER_USER = 10;               // bitta foydalanuvchi ko'p tab ochsa ham server to'lib qolmasin

    private record Client(Long userId, Role role, SseEmitter emitter) {
    }

    private final List<Client> clients = new CopyOnWriteArrayList<>();
    // Sekin internetli brauzer boshqalarni kutib qoldirmasligi uchun yuborish alohida oqimda
    private final ExecutorService sender = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "live-sender");
        t.setDaemon(true);
        return t;
    });

    public SseEmitter subscribe(Long userId, Role role) {
        List<Client> mine = clients.stream().filter(c -> c.userId().equals(userId)).toList();
        if (mine.size() >= MAX_PER_USER) {
            Client oldest = mine.get(0);
            clients.remove(oldest);
            oldest.emitter().complete();
        }
        SseEmitter emitter = new SseEmitter(TIMEOUT_MS);
        Client client = new Client(userId, role, emitter);
        clients.add(client);
        emitter.onCompletion(() -> clients.remove(client));
        emitter.onTimeout(() -> {
            clients.remove(client);
            emitter.complete();
        });
        emitter.onError(e -> clients.remove(client));
        try {
            emitter.send(SseEmitter.event().name("ready").data(Map.of("ok", true), MediaType.APPLICATION_JSON));
        } catch (IOException e) {
            clients.remove(client);
        }
        return emitter;
    }

    public void publish(LiveMessage message) {
        sender.execute(() -> {
            for (Client c : clients) {
                if (!message.isFor(c.userId(), c.role())) continue;
                try {
                    c.emitter().send(SseEmitter.event().name(message.topic())
                            .data(message.data(), MediaType.APPLICATION_JSON));
                } catch (Exception e) {
                    clients.remove(c); // sahifa yopilgan
                }
            }
        });
    }

    /** Proksi va brauzerlar jim turgan ulanishni uzib qo'ymasligi uchun; uzilganlar ham shu yerda tozalanadi. */
    @Scheduled(fixedRate = 25_000)
    public void heartbeat() {
        sender.execute(() -> {
            for (Client c : clients) {
                try {
                    c.emitter().send(SseEmitter.event().comment("ping"));
                } catch (Exception e) {
                    clients.remove(c);
                }
            }
        });
    }

    public int connections() {
        return clients.size();
    }

    @PreDestroy
    void shutdown() {
        clients.forEach(c -> c.emitter().complete());
        sender.shutdownNow();
    }
}
