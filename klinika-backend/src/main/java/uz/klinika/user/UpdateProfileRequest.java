package uz.klinika.user;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import uz.klinika.common.UzPhone;

public record UpdateProfileRequest(
        @NotBlank(message = "Ism bo'sh bo'lmasin")
        @Size(max = 150)
        String fullName,

        @UzPhone
        String phone
) {
}
