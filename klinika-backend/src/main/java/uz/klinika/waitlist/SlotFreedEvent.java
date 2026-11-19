package uz.klinika.waitlist;

import java.time.LocalDate;

/** Shifokorning shu kunida vaqt bo'shadi (qabul bekor qilindi yoki boshqa kunga ko'chirildi). */
public record SlotFreedEvent(Long doctorId, LocalDate date) {
}
