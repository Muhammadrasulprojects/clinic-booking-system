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

    /** Yopilgan qabul bilan biror amal qilib bo'lmasa, foydalanuvchiga tushunarli sabab (kod emas). */
    public String whyClosed() {
        return switch (this) {
            case COMPLETED -> "Bu qabul allaqachon yakunlangan";
            case CANCELLED -> "Bu qabul bekor qilingan";
            case NO_SHOW -> "Bu qabulga bemor kelmagan deb belgilangan";
            default -> "Bu qabul hali faol";
        };
    }
}
