package uz.klinika.telegram;

import com.fasterxml.jackson.databind.JsonNode;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import uz.klinika.config.AppProperties;

import java.util.Map;

/**
 * Telegram Bot API bilan ishlash. Alohida kutubxona ishlatilmagan: bizga atigi uchta so'rov kerak
 * (getMe, sendMessage, getUpdates), ular oddiy HTTP.
 */
@Slf4j
@Component
public class TelegramClient {

    /** getUpdates serverda shuncha soniya kutadi ("long polling"). */
    static final int POLL_SECONDS = 25;

    private final boolean configured;
    private final RestClient http;
    private volatile String username;

    public TelegramClient(AppProperties props) {
        this.configured = props.telegram() != null && props.telegram().configured();
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(5_000);
        factory.setReadTimeout((POLL_SECONDS + 10) * 1_000);
        String token = configured ? props.telegram().botToken().trim() : "disabled";
        this.http = RestClient.builder()
                .baseUrl("https://api.telegram.org/bot" + token)
                .requestFactory(factory)
                .build();
    }

    public boolean configured() {
        return configured;
    }

    /** Bot nomi, masalan "baxamed_bot". null: token berilmagan yoki Telegram bilan hali bog'lanilmagan. */
    public String username() {
        return username;
    }

    /** Bot nomini Telegram'dan so'rab oladi va eslab qoladi. */
    public String fetchUsername() {
        JsonNode response = http.get().uri("/getMe").retrieve().body(JsonNode.class);
        username = response == null ? null : response.path("result").path("username").asText(null);
        return username;
    }

    /** Yangi xabarlar. offset: oxirgi ko'rilgan update_id + 1. */
    public JsonNode fetchUpdates(long offset) {
        JsonNode response = http.get()
                .uri("/getUpdates?offset={offset}&timeout={timeout}", offset, POLL_SECONDS)
                .retrieve()
                .body(JsonNode.class);
        return response == null ? null : response.path("result");
    }

    /** Xabar yuboradi. Xato bo'lsa false qaytaradi, istisno tashlamaydi: xabarnoma asosiy ishni to'xtatmasligi kerak. */
    public boolean sendMessage(long chatId, String text) {
        if (!configured) return false;
        try {
            http.post().uri("/sendMessage")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of("chat_id", chatId, "text", text, "disable_web_page_preview", true))
                    .retrieve()
                    .toBodilessEntity();
            return true;
        } catch (Exception e) {
            log.warn("Telegram xabari yuborilmadi (chat {}): {}", chatId, e.getMessage());
            return false;
        }
    }

    // ---------- 16.7: tugmali menyular ----------

    /** HTML matn va tugmalar bilan xabar. Xato bo'lsa false (istisno tashlamaydi). */
    public boolean send(long chatId, BotReply reply) {
        return post("/sendMessage", body(chatId, reply));
    }

    /** Tugma bosilganda o'sha xabarni almashtiradi: yangi xabarlar chatni to'ldirmaydi. */
    public boolean edit(long chatId, long messageId, BotReply reply) {
        Map<String, Object> b = body(chatId, reply);
        b.put("message_id", messageId);
        return post("/editMessageText", b);
    }

    /** Tugma bosilganini tasdiqlash (aks holda Telegram'da soat belgisi aylanib turadi). text: qisqa bildirishnoma. */
    public void answerCallback(String callbackId, String text) {
        Map<String, Object> b = new java.util.HashMap<>();
        b.put("callback_query_id", callbackId);
        if (text != null) b.put("text", text);
        post("/answerCallbackQuery", b);
    }

    /** Telegram'dagi "Menyu" tugmasida ko'rinadigan buyruqlar, har bir til uchun. */
    public void setCommands(java.util.List<Map<String, String>> commands, String languageCode) {
        Map<String, Object> b = new java.util.HashMap<>();
        b.put("commands", commands);
        if (languageCode != null) b.put("language_code", languageCode);
        post("/setMyCommands", b);
    }

    private static Map<String, Object> body(long chatId, BotReply reply) {
        Map<String, Object> b = new java.util.HashMap<>();
        b.put("chat_id", chatId);
        b.put("text", reply.text());
        b.put("parse_mode", "HTML");
        b.put("disable_web_page_preview", true);
        Map<String, Object> markup = reply.markup();
        if (markup != null) b.put("reply_markup", markup);
        return b;
    }

    private boolean post(String method, Map<String, Object> body) {
        if (!configured) return false;
        try {
            http.post().uri(method).contentType(MediaType.APPLICATION_JSON).body(body).retrieve().toBodilessEntity();
            return true;
        } catch (Exception e) {
            // "message is not modified": foydalanuvchi bir tugmani ikki marta bosdi, xato emas
            if (!String.valueOf(e.getMessage()).contains("not modified")) {
                log.warn("Telegram {} bajarilmadi: {}", method, e.getMessage());
            }
            return false;
        }
    }
}
