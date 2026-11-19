package uz.klinika.family;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public record FamilyMemberRequest(
        @NotBlank(message = "Ism kiritilmagan") @Size(max = 150) String fullName,
        @NotNull(message = "Tug'ilgan sana kiritilmagan")
        @PastOrPresent(message = "Tug'ilgan sana kelajakda bo'lishi mumkin emas") LocalDate birthDate,
        @NotNull(message = "Qarindoshlik tanlanmagan") Relation relation
) {
}
