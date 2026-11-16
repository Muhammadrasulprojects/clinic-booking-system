package uz.klinika.doctor;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

/** Admin yangi shifokor qo'shganda: login akkaunt + shifokor profili birga yaratiladi. */
public record CreateDoctorRequest(
        @NotBlank @Email String email,
        @NotBlank @Size(min = 8, max = 72, message = "Parol 8 dan 72 belgigacha bo'lsin") String password,
        @NotBlank @Size(max = 150) String fullName,
        @Pattern(regexp = "^\\+?[0-9 ()-]{7,20}$", message = "Telefon raqam noto'g'ri") String phone,
        @NotNull Long specialtyId,
        @Size(max = 2000) String bio,
        @Min(0) @Max(70) int experienceYears,
        @Size(max = 500) String photoUrl,
        @NotNull @Min(10) @Max(240) Integer slotMinutes,
        @Size(max = 20) String room,
        // Shifokor bilan birga "Konsultatsiya" xizmati yaratiladi, bu uning narxi
        @NotNull(message = "Konsultatsiya narxi kiritilmagan") @DecimalMin("0") BigDecimal consultationPrice
) {
}
