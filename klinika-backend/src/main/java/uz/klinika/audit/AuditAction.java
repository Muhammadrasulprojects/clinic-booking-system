package uz.klinika.audit;

/**
 * Jurnalga yoziladigan amallar. Nomlar bazada matn sifatida saqlanadi, shuning uchun ularni o'zgartirmang.
 * category: jurnal sahifasidagi guruh filtri uchun.
 */
public enum AuditAction {
    RECORD_CREATED(Category.MEDICAL),          // shifokor tibbiy kartani to'ldirdi
    RECORD_UPDATED(Category.MEDICAL),          // erkin tahrir muddati ichida o'zgartirdi
    RECORD_AMENDED(Category.MEDICAL),          // muddatdan keyin sababi bilan tuzatdi
    RECORD_HISTORY_VIEWED(Category.MEDICAL),   // xodim bemorning tibbiy kartasini ochdi
    RECORD_PDF_DOWNLOADED(Category.MEDICAL),
    LAB_RESULT_UPLOADED(Category.MEDICAL),
    LAB_RESULT_DOWNLOADED(Category.MEDICAL),
    LAB_RESULT_DELETED(Category.MEDICAL),
    LAB_RESULT_RESTORED(Category.MEDICAL),   // 16.12: admin "o'chirilgan" natijani qaytardi
    APPOINTMENT_BOOKED_BY_STAFF(Category.APPOINTMENTS),
    APPOINTMENT_CANCELLED_BY_STAFF(Category.APPOINTMENTS),
    USER_BLOCKED(Category.STAFF),
    USER_UNBLOCKED(Category.STAFF),
    RECEPTIONIST_CREATED(Category.STAFF),
    CASHIER_CREATED(Category.STAFF),
    WAREHOUSE_CREATED(Category.STAFF),
    DOCTOR_CREATED(Category.STAFF),
    DOCTOR_UPDATED(Category.STAFF),
    DOCTOR_DEACTIVATED(Category.STAFF),
    SCHEDULE_CHANGED(Category.STAFF),
    TIME_OFF_ADDED(Category.STAFF),
    TIME_OFF_REMOVED(Category.STAFF),
    REVIEW_DELETED(Category.MARKETING),
    INVOICE_CREATED(Category.MONEY),
    PAYMENT_RECEIVED(Category.MONEY),
    INVOICE_CANCELLED(Category.MONEY),
    ORDER_CREATED(Category.MEDICAL),
    ORDER_CANCELLED(Category.MEDICAL),
    ORDER_COMPLETED(Category.MEDICAL),
    FOLLOW_UP_SET(Category.APPOINTMENTS),
    FOLLOW_UP_REMOVED(Category.APPOINTMENTS),
    COMMISSION_CHANGED(Category.MONEY),
    LABORANT_CREATED(Category.STAFF),
    STOCK_ITEM_SAVED(Category.STOCK),
    STOCK_RECEIVED(Category.STOCK),
    STOCK_DISPENSED(Category.STOCK),
    STOCK_WRITTEN_OFF(Category.STOCK),
    STOCK_ADJUSTED(Category.STOCK),
    SHIFT_OPENED(Category.MONEY),
    SHIFT_CLOSED(Category.MONEY),
    PAYMENT_REFUNDED(Category.MONEY),
    NPS_SUBMITTED(Category.MARKETING),
    SERVICE_COMMISSION_CHANGED(Category.MONEY),
    CHANGE_REQUEST_APPROVED(Category.STAFF),
    CHANGE_REQUEST_REJECTED(Category.STAFF),
    CERTIFICATE_ISSUED(Category.MEDICAL),
    CERTIFICATE_REVOKED(Category.MEDICAL),
    REFERRAL_CREATED(Category.MEDICAL),
    // Paketlar olib tashlangan (19-bosqich): quyidagi uchtasi faqat eski jurnal yozuvlarini o'qish uchun
    PACKAGE_SOLD(Category.MONEY),
    PACKAGE_USED(Category.MONEY),
    PACKAGE_REFUNDED(Category.MONEY),
    PROMO_SAVED(Category.MARKETING),
    PROMO_APPLIED(Category.MARKETING),
    PROMO_REMOVED(Category.MARKETING),
    CRM_CONTACT(Category.MARKETING),
    HEALTH_PROFILE_UPDATED(Category.MEDICAL),
    SERVICE_CATALOG_SAVED(Category.STAFF),     // xizmat katalogi: yaratish, tahrirlash, shifokorlarni ulash

    // ---- xavfsizlik (stage 9) ----
    LOGIN_SUCCESS(Category.SECURITY),
    LOGIN_FAILED(Category.SECURITY),
    LOGOUT(Category.SECURITY),
    LOGOUT_ALL(Category.SECURITY),          // "barcha qurilmalardan chiqish"
    SESSION_REVOKED(Category.SECURITY),     // bitta qurilma seansini yopish
    TOKEN_REUSE_DETECTED(Category.SECURITY),// eski refresh token qayta ishlatildi: o'g'irlangan bo'lishi mumkin
    PASSWORD_CHANGED(Category.SECURITY),
    PASSWORD_RESET_REQUESTED(Category.SECURITY),
    PASSWORD_RESET(Category.SECURITY),
    EMAIL_VERIFIED(Category.SECURITY),
    TWO_FACTOR_ENABLED(Category.SECURITY),
    TWO_FACTOR_DISABLED(Category.SECURITY),
    TWO_FACTOR_RESET(Category.SECURITY),    // admin xodimning 2FA'sini o'chirdi (telefon yo'qolgan)
    TEMP_PASSWORD_ISSUED(Category.SECURITY),// admin parolini unutgan foydalanuvchiga vaqtinchalik parol berdi
    RECOVERY_CODE_USED(Category.SECURITY),
    PERMISSIONS_CHANGED(Category.SECURITY),
    BACKUP_REQUESTED(Category.SECURITY),     // admin qo'lda zaxira nusxa so'radi
    BACKUP_DOWNLOADED(Category.SECURITY),    // admin zaxira nusxani yoki fayllar arxivini yuklab oldi (butun baza!)
    MAIL_SETTINGS_CHANGED(Category.SECURITY), // 16.9: admin email (SMTP) sozlamasini o'zgartirdi yoki .env ga qaytardi

    // ---- boshqa amallar (16.2): alohida yozuvi yo'q har bir muvaffaqiyatli o'zgartirish so'rovi ----
    // Tafsilot ustunida so'rov yo'li (masalan "POST /api/stock/items"), sahifa uni oddiy nomga aylantiradi.
    ACTION_MEDICAL(Category.MEDICAL),
    ACTION_APPOINTMENTS(Category.APPOINTMENTS),
    ACTION_MONEY(Category.MONEY),
    ACTION_STOCK(Category.STOCK),
    ACTION_STAFF(Category.STAFF),
    ACTION_MARKETING(Category.MARKETING),
    ACTION_SECURITY(Category.SECURITY),
    ACTION_OTHER(Category.OTHER);

    public enum Category { MEDICAL, APPOINTMENTS, MONEY, STOCK, STAFF, MARKETING, SECURITY, OTHER }

    private final Category category;

    AuditAction(Category category) {
        this.category = category;
    }

    public Category category() {
        return category;
    }
}
