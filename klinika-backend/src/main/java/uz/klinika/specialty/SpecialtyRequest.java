package uz.klinika.specialty;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record SpecialtyRequest(
        @NotBlank(message = "Nomi kiritilmagan")
        @Size(max = 100)
        String name
) {
}
