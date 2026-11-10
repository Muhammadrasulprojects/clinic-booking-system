package uz.klinika.doctor;

import com.fasterxml.jackson.annotation.JsonInclude;
import uz.klinika.schedule.WorkingHoursDto;
import uz.klinika.specialty.SpecialtyResponse;

import java.util.List;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record DoctorResponse(
        Long id,
        String fullName,
        String phone,
        SpecialtyResponse specialty,
        String bio,
        int experienceYears,
        String photoUrl,
        int slotMinutes,
        boolean active,
        List<WorkingHoursDto> workingHours   // faqat profil sahifasida to'ldiriladi
) {
    public static DoctorResponse from(Doctor d) {
        return from(d, null);
    }

    public static DoctorResponse from(Doctor d, List<WorkingHoursDto> workingHours) {
        return new DoctorResponse(
                d.getId(),
                d.getUser().getFullName(),
                d.getUser().getPhone(),
                SpecialtyResponse.from(d.getSpecialty()),
                d.getBio(),
                d.getExperienceYears(),
                d.getPhotoUrl(),
                d.getSlotMinutes(),
                d.isActive(),
                workingHours);
    }
}
