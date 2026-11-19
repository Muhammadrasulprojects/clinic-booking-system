package uz.klinika.appointment;

import jakarta.validation.constraints.NotNull;

import java.time.LocalDateTime;

/**
 * Masalan: {"doctorId": 1, "serviceId": 3, "startAt": "2026-11-12T10:30:00"} (klinika vaqti bo'yicha).
 * serviceId berilmasa, shifokorning asosiy xizmati (konsultatsiya) olinadi.
 */
public record BookAppointmentRequest(
        @NotNull Long doctorId,
        Long serviceId,
        Long familyMemberId,      // berilmasa, bemor o'zi keladi
        @NotNull LocalDateTime startAt
) {
}
