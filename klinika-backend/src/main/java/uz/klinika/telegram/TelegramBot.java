package uz.klinika.telegram;

import com.fasterxml.jackson.databind.JsonNode;
import jakarta.annotation.PreDestroy;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/**
 * Botga kelgan xabarlarni qabul qiladi. "Long polling": getUpdates so'rovi yangi xabar kelguncha
 * (ko'pi bilan 25 soniya) ochiq turadi. Webhook'dan farqli, bunga tashqi manzil (domen, HTTPS) kerak emas,
 * shuning uchun lokal kompyuterda ham ishlaydi.
 *
 * Alohida oqimda ishlaydi: @Scheduled ishlatilmagan, chunki uzoq kutadigan so'rov
 * eslatma yuboradigan vazifani to'sib qo'ygan bo'lardi.
 * Bir nechta server nusxasi bo'lsa, faqat bittasi so'rashi kerak (yoki webhook'ga o'tish kerak).
 */
@Slf4j
@Component
public class TelegramBot {

    private final TelegramClient client;
    private final TelegramService service;
    private volatile boolean running;
    private Thread thread;

    public TelegramBot(TelegramClient client, TelegramService service) {
        this.client = client;
        this.service = service;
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
                }
                JsonNode updates = client.fetchUpdates(offset);
                if (updates == null || !updates.isArray()) continue;
                for (JsonNode update : updates) {
                    offset = update.path("update_id").asLong() + 1;
                    handle(update.path("message"));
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

    private void handle(JsonNode message) {
        String text = message.path("text").asText("").trim();
        if (text.isEmpty() || !message.path("chat").has("id")) return;
        long chatId = message.path("chat").path("id").asLong();
        // Faqat shaxsiy chat: guruhda tibbiy qabul haqida yozmaymiz
        if (!"private".equals(message.path("chat").path("type").asText())) return;

        String reply;
        try {
            reply = reply(text, chatId);
        } catch (Exception e) {
            log.warn("Telegram buyrug'i bajarilmadi: {}", e.getMessage());
            reply = "Xatolik yuz berdi, keyinroq urinib ko'ring. / Произошла ошибка, попробуйте позже.";
        }
        client.sendMessage(chatId, reply);
    }

    private String reply(String text, long chatId) {
        String[] parts = text.split("\\s+", 2);
        String command = parts[0].toLowerCase();
        int at = command.indexOf('@'); // "/start@baxamed_bot" ko'rinishi
        if (at > 0) command = command.substring(0, at);

        return switch (command) {
            case "/start" -> parts.length > 1 ? service.linkByCode(parts[1].trim(), chatId) : service.help(chatId);
            case "/qabullar", "/appointments" -> service.upcomingText(chatId);
            case "/uzish", "/stop" -> service.unlinkByChat(chatId);
            default -> service.help(chatId);
        };
    }
}
