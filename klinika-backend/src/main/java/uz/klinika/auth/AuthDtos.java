package uz.klinika.auth;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public final class AuthDtos {

    private AuthDtos() {
    }

    public record TwoFactorLoginRequest(
            @NotBlank(message = "Sessiya muddati tugagan. Qaytadan kiring") String challenge,
            @NotBlank(message = "Kodni kiriting") @Size(max = 20) String code
    ) {
    }

    public record ForgotPasswordRequest(
            @NotBlank(message = "Email kiritilmagan") @Email(message = "Email noto'g'ri") String email
    ) {
    }

    public record ResetPasswordRequest(
            @NotBlank @Size(max = 100) String token,
            @NotBlank(message = "Parol kiritilmagan") @Size(max = 72) String password
    ) {
    }

    public record ChangePasswordRequest(
            @NotBlank(message = "Joriy parolni kiriting") String currentPassword,
            @NotBlank(message = "Yangi parolni kiriting") @Size(max = 72) String newPassword
    ) {
    }

    public record CodeRequest(@NotBlank(message = "Kodni kiriting") @Size(max = 20) String code) {
    }

    public record DisableTwoFactorRequest(
            @NotBlank(message = "Parol kiritilmagan") String password,
            @NotBlank(message = "Kodni kiriting") @Size(max = 20) String code
    ) {
    }

    public record VerifyEmailRequest(
            @NotBlank @Email String email,
            @NotBlank @jakarta.validation.constraints.Pattern(regexp = "\\s*\\d{3}\\s*\\d{3}\\s*", message = "Kod 6 ta raqamdan iborat") String code) {
    }
}
