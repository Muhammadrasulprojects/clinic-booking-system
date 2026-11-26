package uz.klinika.user;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

public record LangRequest(
        @NotNull @Pattern(regexp = "uz|ru|en", message = "Til faqat uz, ru yoki en bo'lishi mumkin") String lang
) {
}
