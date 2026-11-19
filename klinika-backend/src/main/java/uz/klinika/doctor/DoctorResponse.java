package uz.klinika.doctor;

import com.fasterxml.jackson.annotation.JsonInclude;
import uz.klinika.review.RatingSummary;
import uz.klinika.schedule.WorkingHoursDto;
import uz.klinika.specialty.SpecialtyResponse;
import uz.klinika.timeoff.DateRange;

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
        int slotMinutes,                      // jadval qadami: qabullar shu oraliqda boshlanadi
        Long roomId,
        String room,                          // xona nomi, masalan "204"
        boolean active,
        Double averageRating,                 // baho bo'lmasa null
        Long reviewCount,
        List<WorkingHoursDto> workingHours,   // faqat profil sahifasida to'ldiriladi
        List<DateRange> timeOff               // faqat profil sahifasida: kelgusi dam olish davrlari
) {
    public DoctorResponse withRating(RatingSummary r) {
        if (r == null) return this;
        return new DoctorResponse(id, fullName, phone, specialty, bio, experienceYears, photoUrl, slotMinutes, roomId,
                room, active, r.average(), r.count(), workingHours, timeOff);
    }

    public static DoctorResponse from(Doctor d) {
        return from(d, null, null);
    }

    public static DoctorResponse from(Doctor d, List<WorkingHoursDto> workingHours, List<DateRange> timeOff) {
        return new DoctorResponse(
                d.getId(),
                d.getUser().getFullName(),
                d.getUser().getPhone(),
                SpecialtyResponse.from(d.getSpecialty()),
                d.getBio(),
                d.getExperienceYears(),
                d.getPhotoUrl(),
                d.getSlotMinutes(),
                d.getRoom() == null ? null : d.getRoom().getId(),
                d.getRoom() == null ? null : d.getRoom().getName(),
                d.isActive(),
                null,
                null,
                workingHours,
                timeOff);
    }
}
