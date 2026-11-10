package uz.klinika.appointment;

import jakarta.validation.constraints.NotNull;

import java.time.LocalDateTime;

/** Masalan: {"doctorId": 1, "startAt": "2026-11-12T10:30:00"} (klinika vaqti bo'yicha) */
public record BookAppointmentRequest(
        @NotNull Long doctorId,
        @NotNull LocalDateTime startAt
) {
}
