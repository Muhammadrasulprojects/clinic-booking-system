package uz.klinika.appointment;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record AppointmentResponse(
        Long id,
        Long doctorId,
        String doctorName,
        String specialtyName,
        Long patientId,
        String patientName,
        String patientPhone,
        Long serviceId,
        String serviceName,
        BigDecimal price,
        LocalDateTime startAt,
        LocalDateTime endAt,
        AppointmentStatus status,
        String doctorNote,
        Integer rating,              // bemor qo'ygan baho (bo'lmasa null)
        LocalDateTime checkedInAt,   // bemor klinikaga kelgan vaqt
        String queueTicket,          // navbat raqami, masalan "A-012"
        LocalDateTime calledAt,      // shifokor chaqirgan vaqt
        LocalDateTime createdAt
) {
    public AppointmentResponse withRating(Integer value) {
        return new AppointmentResponse(id, doctorId, doctorName, specialtyName, patientId, patientName, patientPhone,
                serviceId, serviceName, price, startAt, endAt, status, doctorNote, value,
                checkedInAt, queueTicket, calledAt, createdAt);
    }

    public static AppointmentResponse from(Appointment a) {
        return new AppointmentResponse(
                a.getId(),
                a.getDoctor().getId(),
                a.getDoctor().getUser().getFullName(),
                a.getDoctor().getSpecialty().getName(),
                a.getPatient().getId(),
                a.getPatient().getFullName(),
                a.getPatient().getPhone(),
                a.getService() == null ? null : a.getService().getId(),
                a.getServiceName(),
                a.getPrice(),
                a.getStartAt(),
                a.getEndAt(),
                a.getStatus(),
                a.getDoctorNote(),
                null,
                a.getCheckedInAt(),
                ticket(a.getQueueNumber()),
                a.getCalledAt(),
                a.getCreatedAt());
    }

    public static String ticket(Integer queueNumber) {
        return queueNumber == null ? null : String.format("A-%03d", queueNumber);
    }
}
