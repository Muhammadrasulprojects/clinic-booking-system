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
}
