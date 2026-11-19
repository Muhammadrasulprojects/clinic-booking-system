package uz.klinika.queue;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Kutish zalidagi ekran uchun ma'lumot. Ochiq (kirishsiz) ko'rsatiladi,
 * shuning uchun bemorning ismi yo'q: faqat navbat raqami, shifokor va xona.
 */
public record QueueBoard(LocalDateTime updatedAt, List<Entry> nowServing, List<Entry> waiting) {

    /** waitMinutes: taxminiy kutish vaqti (faqat kutayotganlar uchun; chaqirilganlarda null). */
    public record Entry(String ticket, String doctorName, String specialty, String room, LocalDateTime calledAt,
                        Integer waitMinutes) {
    }
}
