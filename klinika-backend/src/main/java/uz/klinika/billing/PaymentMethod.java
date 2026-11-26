package uz.klinika.billing;

public enum PaymentMethod {
    CASH,       // naqd
    CARD,       // terminal orqali karta
    TRANSFER,   // bank o'tkazmasi
    PACKAGE     // xizmat paketidan hisobga olish (qo'lda tanlanmaydi, faqat paketni qo'llash orqali)
}
