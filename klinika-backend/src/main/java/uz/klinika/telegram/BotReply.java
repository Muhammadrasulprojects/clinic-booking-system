package uz.klinika.telegram;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Botning javobi: HTML matn (Telegram parse_mode=HTML) va ixtiyoriy inline tugmalar.
 * Tugma yo bot ichida harakat (data, 64 baytgacha), yo saytga havola (url).
 */
public record BotReply(String text, List<List<Button>> keyboard) {

    public record Button(String text, String data, String url) {
        public static Button act(String text, String data) {
            return new Button(text, data, null);
        }

        public static Button link(String text, String url) {
            return new Button(text, null, url);
        }
    }

    public static BotReply of(String text) {
        return new BotReply(text, List.of());
    }

    /** Telegram API uchun reply_markup (tugma bo'lmasa null). */
    public Map<String, Object> markup() {
        if (keyboard == null || keyboard.isEmpty()) return null;
        List<List<Map<String, String>>> rows = new ArrayList<>();
        for (List<Button> row : keyboard) {
            List<Map<String, String>> r = new ArrayList<>();
            for (Button b : row) {
                r.add(b.url() != null ? Map.of("text", b.text(), "url", b.url()) : Map.of("text", b.text(), "callback_data", b.data()));
            }
            if (!r.isEmpty()) rows.add(r);
        }
        return Map.of("inline_keyboard", rows);
    }

    /** Tugmalarni yig'ish uchun qulay quruvchi. */
    public static final class Builder {
        private final StringBuilder text = new StringBuilder();
        private final List<List<Button>> rows = new ArrayList<>();

        public Builder line(String s) {
            if (!text.isEmpty()) text.append('\n');
            text.append(s);
            return this;
        }

        public Builder row(Button... buttons) {
            List<Button> r = new ArrayList<>();
            for (Button b : buttons) if (b != null) r.add(b);
            if (!r.isEmpty()) rows.add(r);
            return this;
        }

        /** Tugmalarni n tadan qatorlarga bo'lib qo'shadi. */
        public Builder grid(List<Button> buttons, int perRow) {
            for (int i = 0; i < buttons.size(); i += perRow) {
                rows.add(new ArrayList<>(buttons.subList(i, Math.min(buttons.size(), i + perRow))));
            }
            return this;
        }

        public BotReply build() {
            return new BotReply(text.toString(), rows);
        }
    }

    public static Builder builder() {
        return new Builder();
    }

    /** Foydalanuvchi kiritgan matnni HTML ichiga xavfsiz qo'yish. */
    public static String h(String s) {
        if (s == null) return "";
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }
}
