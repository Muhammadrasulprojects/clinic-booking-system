package uz.klinika.auth;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record RegisterRequest(
        @NotBlank(message = "Email kiritilmagan")
        @Email(message = "Email noto'g'ri")
        String email,

        @NotBlank(message = "Parol kiritilmagan")
        @Size(min = 8, max = 72, message = "Parol 8 dan 72 belgigacha bo'lsin")
        String password,

        @NotBlank(message = "Ism kiritilmagan")
        @Size(max = 150)
        String fullName,

        @Pattern(regexp = "^\\+?[0-9 ()-]{7,20}$", message = "Telefon raqam noto'g'ri")
        String phone,

        // Ixtiyoriy: ro'yxatdan o'tgan paytdagi sayt tili
        @Pattern(regexp = "uz|ru|en", message = "Til faqat uz, ru yoki en bo'lishi mumkin")
        String lang,

        // Ixtiyoriy: do'st taklif kodi
        @Size(max = 12) String referralCode
) {
    public RegisterRequest(String email, String password, String fullName, String phone, String lang) {
        this(email, password, fullName, phone, lang, null);
    }
}
