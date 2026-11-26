package uz.klinika.auth;

import jakarta.validation.constraints.NotBlank;

/** remember: "meni eslab qol" (30 kun). false bo'lsa, seans 12 soatda tugaydi va brauzer yopilganda cookie o'chadi. */
public record LoginRequest(
        @NotBlank(message = "Email kiritilmagan") String email,
        @NotBlank(message = "Parol kiritilmagan") String password,
        Boolean remember
) {
    public LoginRequest(String email, String password) {
        this(email, password, true);
    }

    public boolean rememberMe() {
        return remember == null || remember;
    }
}
