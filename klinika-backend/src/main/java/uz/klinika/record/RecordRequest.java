package uz.klinika.record;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.List;

public record RecordRequest(
        @Size(max = 2000) String complaints,
        @NotBlank(message = "Tashxis kiritilmagan") @Size(max = 2000) String diagnosis,
        // Bo'sh bo'lishi mumkin. To'ldirilsa: harf + 2 raqam, ixtiyoriy nuqta va 1-2 raqam (I10, J45.0)
        @Pattern(regexp = "^$|^[A-Z][0-9]{2}(\\.[0-9]{1,2})?$", message = "XKT-10 kodi noto'g'ri (masalan, I10 yoki J45.0)")
        String icd10Code,
        @Size(max = 4000) String recommendations,
        @NotNull @Size(max = 20, message = "Retseptda ko'pi bilan 20 ta dori bo'lsin")
        List<@Valid @NotNull Item> items,
        // Faqat yopilgan (erkin tahrir muddati o'tgan) kartani tuzatishda majburiy
        @Size(max = 500) String amendReason
) {
    public record Item(
            @NotBlank(message = "Dori nomi kiritilmagan") @Size(max = 150) String drugName,
            @Size(max = 100) String dosage,
            @Size(max = 100) String frequency,
            @Size(max = 100) String duration,
            @Size(max = 200) String note,
            // Ixtiyoriy: kuniga necha mahal va necha kun. Ikkalasi ham to'ldirilsa bemorga ichish eslatmasi yoqiladi
            @Min(1) @Max(6) Integer timesPerDay,
            @Min(1) @Max(365) Integer days,
            // Ixtiyoriy: ombordagi mahsulot va beriladigan miqdor (bo'sh bo'lsa kuniga × kun, yoki 1)
            Long stockItemId,
            @DecimalMin(value = "0.01", message = "Miqdor 0 dan katta bo'lsin") @Digits(integer = 8, fraction = 2) BigDecimal quantity
    ) {
        public Item(String drugName, String dosage, String frequency, String duration, String note,
                    Integer timesPerDay, Integer days) {
            this(drugName, dosage, frequency, duration, note, timesPerDay, days, null, null);
        }

        public Item(String drugName, String dosage, String frequency, String duration, String note) {
            this(drugName, dosage, frequency, duration, note, null, null, null, null);
        }
    }
}
