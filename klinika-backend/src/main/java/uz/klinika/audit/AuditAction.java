package uz.klinika.audit;

/** Jurnalga yoziladigan amallar. Nomlar bazada matn sifatida saqlanadi, shuning uchun ularni o'zgartirmang. */
public enum AuditAction {
    RECORD_CREATED,          // shifokor tibbiy kartani to'ldirdi
    RECORD_UPDATED,          // erkin tahrir muddati ichida o'zgartirdi
    RECORD_AMENDED,          // muddatdan keyin sababi bilan tuzatdi
    RECORD_HISTORY_VIEWED,   // shifokor bemorning tibbiy tarixini ochdi
    RECORD_PDF_DOWNLOADED,
    LAB_RESULT_UPLOADED,
    LAB_RESULT_DOWNLOADED,
    LAB_RESULT_DELETED,
    APPOINTMENT_BOOKED_BY_STAFF,
    APPOINTMENT_CANCELLED_BY_STAFF,
    USER_BLOCKED,
    USER_UNBLOCKED,
    RECEPTIONIST_CREATED,
    DOCTOR_CREATED,
    DOCTOR_UPDATED,
    DOCTOR_DEACTIVATED,
    SCHEDULE_CHANGED,
    TIME_OFF_ADDED,
    TIME_OFF_REMOVED,
    REVIEW_DELETED,
    INVOICE_CREATED,
    PAYMENT_RECEIVED,
    INVOICE_CANCELLED,
    ORDER_CREATED,
    ORDER_CANCELLED,
    ORDER_COMPLETED,
    FOLLOW_UP_SET,
    FOLLOW_UP_REMOVED,
    COMMISSION_CHANGED,
    LABORANT_CREATED,
    STOCK_ITEM_SAVED,
    STOCK_RECEIVED,
    STOCK_DISPENSED,
    STOCK_WRITTEN_OFF,
    STOCK_ADJUSTED,
    SHIFT_OPENED,
    SHIFT_CLOSED,
    PAYMENT_REFUNDED,
    NPS_SUBMITTED,
    SERVICE_COMMISSION_CHANGED
}
