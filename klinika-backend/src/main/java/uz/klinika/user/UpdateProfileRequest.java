package uz.klinika.user;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record UpdateProfileRequest(
        @NotBlank(message = "Ism bo'sh bo'lmasin")
        @Size(max = 150)
        String fullName,

        @Pattern(regexp = "^\\+?[0-9 ()-]{7,20}$", message = "Telefon raqam noto'g'ri")
        String phone
) {
}
