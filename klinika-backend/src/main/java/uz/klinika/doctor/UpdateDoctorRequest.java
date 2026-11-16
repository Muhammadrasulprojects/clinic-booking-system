package uz.klinika.doctor;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record UpdateDoctorRequest(
        @NotBlank @Size(max = 150) String fullName,
        @Pattern(regexp = "^\\+?[0-9 ()-]{7,20}$", message = "Telefon raqam noto'g'ri") String phone,
        @NotNull Long specialtyId,
        @Size(max = 2000) String bio,
        @Min(0) @Max(70) int experienceYears,
        @Size(max = 500) String photoUrl,
        @NotNull @Min(10) @Max(240) Integer slotMinutes,
        @Size(max = 20) String room
) {
}
