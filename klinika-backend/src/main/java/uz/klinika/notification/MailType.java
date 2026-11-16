package uz.klinika.notification;

public enum MailType {
    BOOKED,              // bemor yozildi
    CONFIRMED,           // shifokor tasdiqladi
    RESCHEDULED,         // bemor vaqtni ko'chirdi
    CANCELLED,           // bemor o'zi bekor qildi
    CANCELLED_BY_CLINIC, // shifokor ta'tilga chiqdi
    REMINDER             // qabuldan bir kun oldin
}
