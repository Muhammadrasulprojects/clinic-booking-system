package uz.klinika.appointment;

import java.time.LocalDateTime;

public record AppointmentResponse(
        Long id,
        Long doctorId,
        String doctorName,
        String specialtyName,
        Long patientId,
        String patientName,
        String patientPhone,
        LocalDateTime startAt,
        LocalDateTime endAt,
        AppointmentStatus status,
        LocalDateTime createdAt
) {
    public static AppointmentResponse from(Appointment a) {
        return new AppointmentResponse(
                a.getId(),
                a.getDoctor().getId(),
                a.getDoctor().getUser().getFullName(),
                a.getDoctor().getSpecialty().getName(),
                a.getPatient().getId(),
                a.getPatient().getFullName(),
                a.getPatient().getPhone(),
                a.getStartAt(),
                a.getEndAt(),
                a.getStatus(),
                a.getCreatedAt());
    }
}
