package uz.klinika.appointment;

import jakarta.validation.constraints.NotNull;

import java.time.LocalDateTime;

/** Masalan: {"startAt": "2026-11-14T15:00:00"}. Shifokor o'zgarmaydi, faqat vaqt. */
public record RescheduleRequest(@NotNull LocalDateTime startAt) {
}
