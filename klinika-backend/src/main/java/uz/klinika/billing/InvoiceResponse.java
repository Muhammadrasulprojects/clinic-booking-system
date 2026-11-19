package uz.klinika.billing;

import com.fasterxml.jackson.annotation.JsonInclude;
import uz.klinika.appointment.Appointment;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record InvoiceResponse(
        Long id,
        Long appointmentId,
        LocalDateTime appointmentAt,
        Long patientId,
        String patientName,        // qabulga kelgan kishi (oila a'zosi bo'lishi mumkin)
        String accountName,        // akkaunt egasi
        String doctorName,
        String description,
        BigDecimal amount,
        BigDecimal discount,
        BigDecimal payable,        // chegirmadan keyin to'lanishi kerak
        BigDecimal paid,
        BigDecimal debt,
        InvoiceStatus status,
        LocalDateTime createdAt,
        List<PaymentResponse> payments   // faqat bitta hisob ochilganda to'ldiriladi
) {
    public static InvoiceResponse from(Invoice i, List<PaymentResponse> payments) {
        Appointment a = i.getAppointment();
        return new InvoiceResponse(i.getId(), a.getId(), a.getStartAt(), i.getPatient().getId(), a.getPersonName(),
                i.getPatient().getFullName(), i.getDoctor().getUser().getFullName(), i.getDescription(),
                i.getAmount(), i.getDiscount(), i.payable(), i.getPaid(), i.debt(), i.getStatus(), i.getCreatedAt(),
                payments);
    }

    public static InvoiceResponse from(Invoice i) {
        return from(i, null);
    }
}
