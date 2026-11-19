package uz.klinika.followup;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public record FollowUpRequest(
        @NotNull LocalDate dueDate,
        @Size(max = 300) String note
) {
}
