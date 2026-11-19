package uz.klinika.notification;

import java.time.LocalDate;

/** Kutish ro'yxatidagi bemorga: "siz kutgan kunda vaqt bo'shadi". */
public record WaitlistNoticeEvent(
        String to,
        Long chatId,
        String lang,
        String patientName,
        Long doctorId,
        String doctorName,
        LocalDate date
) {
}
