package uz.klinika.referral;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;

public final class ReferralDtos {

    private ReferralDtos() {
    }

    public record CreateRequest(
            @NotNull(message = "Mutaxassislikni tanlang") Long specialtyId,
            Long doctorId,
            @NotBlank(message = "Yo'llanma sababini yozing") @Size(max = 500) String reason,
            boolean urgent
    ) {
    }

    /** status: OPEN (hali yozilmagan), BOOKED (shu mutaxassislikka qabul olingan), CANCELLED. */
    public record Response(Long id, Long appointmentId, Long patientId, Long familyMemberId, String personName,
                           String patientPhone, String fromDoctor, Long specialtyId, String specialtyName,
                           Long toDoctorId, String toDoctorName, String reason, boolean urgent, String status,
                           Long bookedAppointmentId, LocalDateTime createdAt) {
    }
}
