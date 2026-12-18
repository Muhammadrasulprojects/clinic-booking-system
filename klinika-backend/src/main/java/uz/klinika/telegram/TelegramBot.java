package uz.klinika.telegram;

import com.fasterxml.jackson.databind.JsonNode;
import jakarta.annotation.PreDestroy;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Botga kelgan xabar va tugma bosishlarini qabul qiladi. "Long polling": getUpdates so'rovi yangi xabar kelguncha
 * (ko'pi bilan 25 soniya) ochiq turadi. Webhook'dan farqli, bunga tashqi manzil (domen, HTTPS) kerak emas,
 * shuning uchun lokal kompyuterda ham ishlaydi.
 *
 * Alohida oqimda ishlaydi: @Scheduled ishlatilmagan, chunki uzoq kutadigan so'rov eslatma yuboradigan vazifani
 * to'sib qo'ygan bo'lardi. Javob mazmunini BotRouter tuzadi. Bir chatdan 10 soniyada 15 tadan ko'p so'rov
 * kelsa, ortiqchasi jimgina tashlab yuboriladi (tugmani tinmay bosish botni band qilmasin).
 * Bir nechta server nusxasi bo'lsa, faqat bittasi so'rashi kerak (yoki webhook'ga o'tish kerak).
 */
@Slf4j
@Component
public class TelegramBot {

    private static final int BURST = 15;
    private static final long WINDOW_MS = 10_000;

    private final TelegramClient client;
    private final BotRouter router;
    private final Map<Long, long[]> rate = new ConcurrentHashMap<>(); // chatId -> [oyna boshi, soni]
    private volatile boolean running;
    private Thread thread;

    public TelegramBot(TelegramClient client, BotRouter router) {
        this.client = client;
        this.router = router;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void start() {
        if (!client.configured()) {
            log.info("Telegram bot o'chiq: TELEGRAM_BOT_TOKEN berilmagan");
            return;
        }
        running = true;
        thread = new Thread(this::loop, "telegram-bot");
        thread.setDaemon(true);
        thread.start();
    }

    @PreDestroy
    public void stop() {
        running = false;
        if (thread != null) thread.interrupt();
    }

    private void loop() {
        long offset = 0;
        while (running) {
            try {
                if (client.username() == null) {
                    log.info("Telegram bot ishga tushdi: @{}", client.fetchUsername());
                    registerCommands();
                }
                JsonNode updates = client.fetchUpdates(offset);
                if (updates == null || !updates.isArray()) continue;
                for (JsonNode update : updates) {
                    offset = update.path("update_id").asLong() + 1;
                    try {
                        if (update.has("callback_query")) onCallback(update.path("callback_query"));
                        else if (update.has("message")) onMessage(update.path("message"));
                    } catch (Exception e) {
                        log.warn("Telegram xabari qayta ishlanmadi: {}", e.getMessage());
                    }
                }
            } catch (Exception e) {
                if (!running) return;
                log.warn("Telegram bilan bog'lanishda xato, 10 soniyadan keyin qayta uriniladi: {}", e.getMessage());
                try {
                    Thread.sleep(10_000);
                } catch (InterruptedException interrupted) {
                    return;
                }
            }
        }
    }

    private void onMessage(JsonNode message) {
        String text = message.path("text").asText("").trim();
        if (text.isEmpty() || !message.path("chat").has("id")) return;
        // Faqat shaxsiy chat: guruhda tibbiy qabul haqida yozmaymiz
        if (!"private".equals(message.path("chat").path("type").asText())) return;
        long chatId = message.path("chat").path("id").asLong();
        if (!allow(chatId)) return;
        BotReply reply;
        try {
            reply = router.onText(chatId, text, message.path("from").path("language_code").asText(null));
        } catch (Exception e) {
            log.warn("Telegram buyrug'i bajarilmadi: {}", e.getMessage());
            reply = BotReply.of("Xatolik yuz berdi, keyinroq urinib ko'ring. / Произошла ошибка, попробуйте позже.");
        }
        client.send(chatId, reply);
    }

    private void onCallback(JsonNode cq) {
        String id = cq.path("id").asText();
        JsonNode message = cq.path("message");
        if (!message.path("chat").has("id") || !"private".equals(message.path("chat").path("type").asText())) {
            client.answerCallback(id, null);
            return;
        }
        long chatId = message.path("chat").path("id").asLong();
        if (!allow(chatId)) {
            client.answerCallback(id, "⏳");
            return;
        }
        BotReply reply;
        try {
            reply = router.onCallback(chatId, cq.path("data").asText("m"), cq.path("from").path("language_code").asText(null));
        } catch (Exception e) {
            log.warn("Telegram tugmasi bajarilmadi: {}", e.getMessage());
            reply = BotReply.of("Xatolik yuz berdi, keyinroq urinib ko'ring. / Произошла ошибка, попробуйте позже.");
        }
        client.answerCallback(id, null);
        // Eski xabarni almashtiramiz; bo'lmasa (masalan, 48 soatdan eski xabar) yangisini yuboramiz
        if (!client.edit(chatId, message.path("message_id").asLong(), reply)) client.send(chatId, reply);
    }

    private boolean allow(long chatId) {
        long now = System.currentTimeMillis();
        long[] w = rate.compute(chatId, (k, v) -> v == null || now - v[0] > WINDOW_MS ? new long[]{now, 1} : new long[]{v[0], v[1] + 1});
        if (rate.size() > 10_000) rate.clear(); // xotira o'smasin
        return w[1] <= BURST;
    }

    /** Telegram'dagi "Menyu" ro'yxati: foydalanuvchi buyruqlarni yodlamaydi. Har bir til uchun alohida. */
    private void registerCommands() {
        client.setCommands(commands("Asosiy menyu", "Qabullarim", "Qabulga yozilish", "Bugungi navbat / jadval",
                "Tahlil natijalari", "Bugungi dorilar", "To'lovlar va qarz", "Ertangi qabullar (xodim)",
                "Klinika manzili va telefoni", "Tilni almashtirish", "Xabarnomalarni o'chirish"), null);
        client.setCommands(commands("Главное меню", "Мои приёмы", "Записаться на приём", "Очередь / расписание на сегодня",
                "Результаты анализов", "Лекарства на сегодня", "Оплаты и долг", "Приёмы на завтра (сотрудники)",
                "Адрес и телефон клиники", "Сменить язык", "Отключить уведомления"), "ru");
        client.setCommands(commands("Main menu", "My visits", "Book a visit", "Today's queue / schedule",
                "Test results", "Today's medicines", "Payments and debt", "Tomorrow's visits (staff)",
                "Clinic address and phone", "Change language", "Turn off notifications"), "en");
    }

    private static List<Map<String, String>> commands(String... d) {
        String[] names = {"menu", "qabullar", "yozilish", "bugun", "natijalar", "dorilar", "tolovlar", "ertaga", "klinika", "til", "uzish"};
        return java.util.stream.IntStream.range(0, names.length)
                .mapToObj(i -> Map.of("command", names[i], "description", d[i])).toList();
    }
}
