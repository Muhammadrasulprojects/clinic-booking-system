package uz.klinika.queue;

/**
 * Shifokorning bugungi navbati: kutayotganlar soni va yangi kelgan bemor uchun taxminiy kutish vaqti.
 * Taxmin: oldidagi bemorlarning qabul vaqti yig'indisi (+ xonadagi bemorning yarmi). Haqiqiy vaqt farq qilishi mumkin.
 */
public record DoctorWait(Long doctorId, String doctorName, int waiting, boolean inService, int estimatedMinutes) {
}
