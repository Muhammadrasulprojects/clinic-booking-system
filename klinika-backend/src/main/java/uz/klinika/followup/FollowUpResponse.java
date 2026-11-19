package uz.klinika.followup;

import java.time.LocalDate;

public record FollowUpResponse(
        Long id,
        Long appointmentId,
        Long doctorId,
        String doctorName,
        String specialtyName,
        String patientName,      // kim kelishi kerak (oila a'zosi yoki akkaunt egasi)
        LocalDate dueDate,
        String note
) {
    public static FollowUpResponse from(FollowUp f) {
        return new FollowUpResponse(f.getId(), f.getAppointment().getId(), f.getDoctor().getId(),
                f.getDoctor().getUser().getFullName(), f.getDoctor().getSpecialty().getName(), f.personName(),
                f.getDueDate(), f.getNote());
    }
}
