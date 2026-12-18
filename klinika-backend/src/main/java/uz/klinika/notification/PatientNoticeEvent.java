package uz.klinika.notification;

/**
 * Bemorga umumiy xabar: tahlil tayyor, qayta qabul vaqti keldi va h.k. Matn tayyor holda keladi.
 * action (16.12, ixtiyoriy): Telegram'da xabar ostida bir bosishli tugma (masalan, dori eslatmasida "✅ Ichdim").
 */
public record PatientNoticeEvent(
        String to,
        Long chatId,
        String lang,
        String patientName,
        String subject,
        String text,
        String path,      // saytdagi manzil, masalan "/my/records"
        String action     // bot tugmasi ma'lumoti (callback_data) yoki null
) {
    public PatientNoticeEvent(String to, Long chatId, String lang, String patientName, String subject, String text, String path) {
        this(to, chatId, lang, patientName, subject, text, path, null);
    }
}
