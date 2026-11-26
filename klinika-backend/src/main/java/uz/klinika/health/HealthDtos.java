package uz.klinika.health;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Past;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

public final class HealthDtos {

    private HealthDtos() {
    }

    public record Request(
            @Past(message = "Tug'ilgan sana o'tmishda bo'lsin") LocalDate birthDate,
            @Pattern(regexp = "MALE|FEMALE", message = "Jins noto'g'ri") String gender,
            @Pattern(regexp = "O|A|B|AB", message = "Qon guruhi noto'g'ri") String bloodGroup,
            @Pattern(regexp = "POSITIVE|NEGATIVE", message = "Rezus noto'g'ri") String rh,
            @Min(30) @Max(260) Integer heightCm,
            @DecimalMin("1") @DecimalMax("500") BigDecimal weightKg,
            @Size(max = 1000) String allergies,
            @Size(max = 1000) String chronicConditions,
            @Size(max = 1000) String currentMedications,
            @Size(max = 1000) String notes
    ) {
    }

    public record Response(Long familyMemberId, LocalDate birthDate, String gender, String bloodGroup, String rh,
                           Integer heightCm, BigDecimal weightKg, String allergies, String chronicConditions,
                           String currentMedications, String notes, LocalDateTime updatedAt, boolean filled) {
        static Response empty(Long memberId, LocalDate birthDate) {
            return new Response(memberId, birthDate, null, null, null, null, null, null, null, null, null, null, false);
        }
    }
}
