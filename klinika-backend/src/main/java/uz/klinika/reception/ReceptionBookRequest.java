package uz.klinika.reception;

import jakarta.validation.constraints.NotNull;

import java.time.LocalDateTime;

public record ReceptionBookRequest(
        @NotNull Long patientId,
        Long familyMemberId,     // null: bemorning o'zi; aks holda uning oila a'zosi
        @NotNull Long doctorId,
        Long serviceId,
        @NotNull LocalDateTime startAt
) {
}
