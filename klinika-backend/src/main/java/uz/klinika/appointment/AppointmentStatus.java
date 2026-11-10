package uz.klinika.appointment;

/**
 * Qabul holatlari:
 * PENDING  -> CONFIRMED (shifokor tasdiqladi)
 * PENDING / CONFIRMED -> COMPLETED yoki NO_SHOW (qabul vaqti kelgandan keyin)
 * PENDING / CONFIRMED -> CANCELLED (bemor bekor qildi yoki shifokor faolsizlantirildi)
 */
public enum AppointmentStatus {
    PENDING,
    CONFIRMED,
    COMPLETED,
    CANCELLED,
    NO_SHOW;

    public boolean isActive() {
        return this == PENDING || this == CONFIRMED;
    }
}
