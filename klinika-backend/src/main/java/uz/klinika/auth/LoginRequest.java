package uz.klinika.auth;

import jakarta.validation.constraints.NotBlank;

public record LoginRequest(
        @NotBlank(message = "Email kiritilmagan") String email,
        @NotBlank(message = "Parol kiritilmagan") String password
) {
}
