package uz.klinika.security;

import uz.klinika.common.BadRequestException;

import java.util.Locale;
import java.util.Set;

/**
 * Parol talablari (yangi parol o'rnatilganda: ro'yxatdan o'tish, xodim yaratish, parolni almashtirish va tiklash).
 * Mavjud parollarga tegmaydi: foydalanuvchi keyingi safar o'zgartirganda talab qo'llanadi.
 *
 * Qoidalar NIST tavsiyasiga yaqin: uzunlik muhim, "kamida bitta belgi" kabi murakkab talablar o'rniga
 * eng ko'p tarqalgan va shaxsiy ma'lumotdan iborat parollar rad etiladi.
 */
public final class PasswordPolicy {

    public static final int MIN_LENGTH = 8;
    public static final int MAX_LENGTH = 72; // BCrypt 72 baytdan uzunini hisobga olmaydi

    private static final Set<String> COMMON = Set.of(
            "12345678", "123456789", "1234567890", "password", "password1", "password123", "qwerty123",
            "qwertyuiop", "11111111", "00000000", "12341234", "87654321", "iloveyou", "admin123", "admin1234",
            "administrator", "welcome1", "letmein1", "abc12345", "parol123", "parol1234", "qwerty12", "1q2w3e4r",
            "1qaz2wsx", "zaq12wsx", "q1w2e3r4", "asdfghjk", "baxamed1", "baxamed123", "klinika1", "klinika123",
            "tashkent", "toshkent", "uzbekistan", "o'zbekiston", "samarqand", "passw0rd", "p@ssw0rd", "sunshine",
            "football", "princess", "dragon12", "monkey12", "michael1", "superman", "123qweasd", "qweasdzxc");

    private PasswordPolicy() {
    }

    public static void check(String password, String email, String fullName) {
        if (password == null || password.length() < MIN_LENGTH || password.length() > MAX_LENGTH) {
            throw new BadRequestException("Parol 8 dan 72 belgigacha bo'lsin");
        }
        String lower = password.toLowerCase(Locale.ROOT);
        if (!lower.chars().anyMatch(Character::isLetter) || !password.chars().anyMatch(Character::isDigit)) {
            throw new BadRequestException("Parolda kamida bitta harf va bitta raqam bo'lsin");
        }
        if (lower.chars().distinct().count() < 4) {
            throw new BadRequestException("Parol juda oddiy: bir xil belgilar takrorlanmasin");
        }
        if (COMMON.contains(lower)) {
            throw new BadRequestException("Bu parol juda keng tarqalgan. Boshqa parol tanlang");
        }
        if (email != null) {
            String local = email.toLowerCase(Locale.ROOT).split("@")[0];
            if (local.length() >= 4 && lower.contains(local)) {
                throw new BadRequestException("Parolda emailingiz bo'lmasin");
            }
        }
        if (fullName != null) {
            for (String part : fullName.toLowerCase(Locale.ROOT).split("\\s+")) {
                if (part.length() >= 4 && lower.contains(part)) {
                    throw new BadRequestException("Parolda ismingiz yoki familiyangiz bo'lmasin");
                }
            }
        }
    }
}
