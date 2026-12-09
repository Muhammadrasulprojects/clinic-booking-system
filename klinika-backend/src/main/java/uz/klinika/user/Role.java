package uz.klinika.user;

public enum Role {
    PATIENT,
    DOCTOR,
    ADMIN,
    RECEPTIONIST,  // registrator: bemorlarni yozadi, kelganini belgilaydi, kassa
    LABORANT,      // laborant: shifokor buyurtgan tahlillar natijasini yuklaydi
    CASHIER,       // kassir (16.6): faqat kassa — hisob, to'lov, qaytarish, smena
    WAREHOUSE      // omborchi / zav. sklad (16.6): faqat ombor — kirim, chiqim, hisobdan chiqarish
}
