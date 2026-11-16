package uz.klinika.reception;

import jakarta.validation.constraints.NotNull;

import java.time.LocalDateTime;

public record ReceptionBookRequest(
        @NotNull Long patientId,
        @NotNull Long doctorId,
        Long serviceId,
        @NotNull LocalDateTime startAt
) {
}
