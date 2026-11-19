package uz.klinika.chat;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;
import java.util.List;

public final class ChatDtos {

    private ChatDtos() {
    }

    public record SendRequest(@NotBlank(message = "Xabar bo'sh bo'lmasin") @Size(max = 1000, message = "Xabar 1000 belgidan oshmasin") String body) {
    }

    public record Message(Long id, boolean fromDoctor, boolean mine, String body, LocalDateTime createdAt, boolean read) {
    }

    /** open: yozish mumkinmi (qabul bekor qilinmagan va 7 kunlik muddat o'tmagan). closesAt: yozish tugaydigan vaqt. */
    public record Thread(Long appointmentId, String withName, boolean open, LocalDateTime closesAt, List<Message> messages) {
    }

    public record Unread(Long appointmentId, long count) {
    }
}
