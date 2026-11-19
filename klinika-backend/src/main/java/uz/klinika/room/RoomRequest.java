package uz.klinika.room;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RoomRequest(
        @NotBlank(message = "Xona raqami kiritilmagan") @Size(max = 20) String name,
        @Size(max = 150) String description
) {
}
