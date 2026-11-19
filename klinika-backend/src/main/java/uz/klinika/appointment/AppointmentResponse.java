package uz.klinika.appointment;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record AppointmentResponse(
        Long id,
        Long doctorId,
        String doctorName,
        String specialtyName,
        Long patientId,              // akkaunt egasi
        String patientName,          // qabulga keladigan kishi (oila a'zosi bo'lsa, uning ismi)
        String patientPhone,
        Long familyMemberId,         // null: egasining o'zi
        String accountName,          // oila a'zosi uchun: akkaunt egasining ismi
        Long serviceId,
        String serviceName,
        BigDecimal price,
        LocalDateTime startAt,
        LocalDateTime endAt,
        AppointmentStatus status,
        boolean hasRecord,           // tibbiy yozuv (xulosa, retsept) bormi
        Integer rating,              // bemor qo'ygan baho (bo'lmasa null)
        LocalDateTime checkedInAt,   // bemor klinikaga kelgan vaqt
        String queueTicket,          // navbat raqami, masalan "A-012"
        LocalDateTime calledAt,      // shifokor chaqirgan vaqt
        LocalDateTime createdAt
) {
    public AppointmentResponse with(Integer ratingValue, boolean recordExists) {
        return new AppointmentResponse(id, doctorId, doctorName, specialtyName, patientId, patientName, patientPhone,
                familyMemberId, accountName,                serviceId, serviceName, price, startAt, endAt, status, recordExists, ratingValue,
                checkedInAt, queueTicket, calledAt, createdAt);
    }

    public static AppointmentResponse from(Appointment a) {
        return new AppointmentResponse(
                a.getId(),
                a.getDoctor().getId(),
                a.getDoctor().getUser().getFullName(),
                a.getDoctor().getSpecialty().getName(),
                a.getPatient().getId(),
                a.getPersonName(),
                a.getPatient().getPhone(),
                a.getFamilyMemberId(),
                a.getFamilyMember() == null ? null : a.getPatient().getFullName(),
                a.getService() == null ? null : a.getService().getId(),
                a.getServiceName(),
                a.getPrice(),
                a.getStartAt(),
                a.getEndAt(),
                a.getStatus(),
                false,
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
