package uz.klinika.orders;

import java.time.LocalDateTime;

public record OrderResponse(
        Long id,
        OrderKind kind,
        Long appointmentId,
        LocalDateTime appointmentAt,
        String patientName,          // kimga buyurilgan (oila a'zosi yoki akkaunt egasi)
        String doctorName,
        String title,
        String note,
        Long targetSpecialtyId,
        String targetSpecialtyName,
        OrderStatus status,
        LocalDateTime createdAt,
        LocalDateTime doneAt,
        Long patientId,              // akkaunt egasi (bemor kartasiga havola uchun)
        Long familyMemberId,         // null: egasining o'zi
        String cancelReason,         // 16.11: bekor qilish sababi
        LocalDateTime cancelledAt
) {
    public static OrderResponse from(ClinicalOrder o) {
        return new OrderResponse(o.getId(), o.getKind(), o.getAppointment().getId(), o.getAppointment().getStartAt(),
                o.personName(), o.getDoctor().getUser().getFullName(), o.getTitle(), o.getNote(),
                o.getTargetSpecialty() == null ? null : o.getTargetSpecialty().getId(),
                o.getTargetSpecialty() == null ? null : o.getTargetSpecialty().getName(),
                o.getStatus(), o.getCreatedAt(), o.getDoneAt(),
                o.getAppointment().getPatient().getId(), o.getAppointment().getFamilyMemberId(),
                o.getCancelReason(), o.getCancelledAt());
    }
}
