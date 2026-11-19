package uz.klinika.user;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

public record LangRequest(
        @NotNull @Pattern(regexp = "uz|ru", message = "Til faqat uz yoki ru bo'lishi mumkin") String lang
) {
}
