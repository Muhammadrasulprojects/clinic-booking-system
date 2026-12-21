package uz.klinika.doctor;

import uz.klinika.common.UzPhone;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record UpdateDoctorRequest(
        @NotBlank @Size(max = 150) String fullName,
        @UzPhone String phone,
        @NotNull Long specialtyId,
        @Size(max = 2000) String bio,
        @Min(0) @Max(70) int experienceYears,
        @Size(max = 500) String photoUrl,
        @NotNull @Min(10) @Max(240) Integer slotMinutes,
        Long roomId
) {
}
