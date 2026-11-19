package uz.klinika.notification;

/** Bemorga umumiy xabar: tahlil tayyor, qayta qabul vaqti keldi va h.k. Matn tayyor holda keladi. */
public record PatientNoticeEvent(
        String to,
        Long chatId,
        String lang,
        String patientName,
        String subject,
        String text,
        String path       // saytdagi manzil, masalan "/my/records"
) {
}
