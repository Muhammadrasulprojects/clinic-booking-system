package uz.klinika.waitlist;

import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;

public record WaitlistRequest(@NotNull Long doctorId, @NotNull LocalDate date) {
}
