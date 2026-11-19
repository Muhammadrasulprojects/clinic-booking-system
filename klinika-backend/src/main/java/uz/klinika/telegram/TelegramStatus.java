package uz.klinika.telegram;

/**
 * available: bot sozlangan va ishlayapti; linked: shu foydalanuvchi ulagan;
 * url: ulash havolasi (faqat "ulash" so'ralganda to'ldiriladi).
 */
public record TelegramStatus(boolean available, boolean linked, String botUsername, String url) {
}
