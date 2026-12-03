package uz.klinika.billing;

public enum PaymentMethod {
    CASH,       // naqd
    CARD,       // terminal orqali karta
    TRANSFER,   // bank o'tkazmasi
    PACKAGE     // eski to'lovlar uchun: paketlar olib tashlangan, yangi to'lovda tanlab bo'lmaydi
}
