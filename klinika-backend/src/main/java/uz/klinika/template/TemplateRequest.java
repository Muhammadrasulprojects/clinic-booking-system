package uz.klinika.template;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import uz.klinika.record.RecordRequest.Item;

import java.util.List;

public record TemplateRequest(
        @NotBlank(message = "Shablon nomini kiriting") @Size(max = 100) String name,
        @Size(max = 2000) String complaints,
        @Size(max = 2000) String diagnosis,
        @Pattern(regexp = "^$|^[A-Z][0-9]{2}(\\.[0-9]{1,2})?$", message = "XKT-10 kodi noto'g'ri (masalan, I10 yoki J45.0)")
        String icd10Code,
        @Size(max = 4000) String recommendations,
        @NotNull @Size(max = 20) List<@Valid @NotNull Item> items
) {
}
