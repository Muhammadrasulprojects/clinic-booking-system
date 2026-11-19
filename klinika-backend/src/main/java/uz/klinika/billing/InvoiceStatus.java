package uz.klinika.billing;

/** UNPAID -> PARTIAL -> PAID. CANCELLED: to'lov qabul qilinmagan hisob xato yaratilgan bo'lsa bekor qilinadi. */
public enum InvoiceStatus {
    UNPAID,
    PARTIAL,
    PAID,
    CANCELLED
}
