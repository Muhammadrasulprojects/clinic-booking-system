package uz.klinika.schedule;

import java.time.LocalDateTime;

public record SlotResponse(LocalDateTime startAt, LocalDateTime endAt) {
}
