package uz.klinika.user;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Admin yangi registrator akkauntini yaratadi. */
public record CreateStaffRequest(
        @NotBlank @Email String email,
        @NotBlank @Size(min = 8, max = 72, message = "Parol 8 dan 72 belgigacha bo'lsin") String password,
        @NotBlank @Size(max = 150) String fullName,
        @Pattern(regexp = "^\\+?[0-9 ()-]{7,20}$", message = "Telefon raqam noto'g'ri") String phone
) {
}
