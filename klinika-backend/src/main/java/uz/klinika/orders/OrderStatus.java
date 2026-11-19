package uz.klinika.orders;

/** ORDERED -> IN_PROGRESS -> DONE (tahlil). Yo'llanma ORDERED holatida turadi. CANCELLED: shifokor bekor qildi. */
public enum OrderStatus {
    ORDERED,
    IN_PROGRESS,
    DONE,
    CANCELLED
}
