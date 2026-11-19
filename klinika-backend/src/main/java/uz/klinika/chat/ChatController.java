package uz.klinika.chat;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import uz.klinika.security.CurrentUser;

import java.util.List;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class ChatController {

    private final ChatService chatService;

    @GetMapping("/appointments/chat/unread")
    public List<ChatDtos.Unread> patientUnread(@AuthenticationPrincipal CurrentUser current) {
        return chatService.patientUnread(current.id());
    }

    @GetMapping("/appointments/{id}/chat")
    public ChatDtos.Thread patientThread(@AuthenticationPrincipal CurrentUser current, @PathVariable Long id) {
        return chatService.patientThread(current.id(), id);
    }

    @PostMapping("/appointments/{id}/chat")
    public ChatDtos.Thread patientSend(@AuthenticationPrincipal CurrentUser current, @PathVariable Long id,
                                       @Valid @RequestBody ChatDtos.SendRequest req) {
        return chatService.patientSend(current.id(), id, req.body());
    }

    @GetMapping("/doctor/chat/unread")
    public List<ChatDtos.Unread> doctorUnread(@AuthenticationPrincipal CurrentUser current) {
        return chatService.doctorUnread(current.id());
    }

    @GetMapping("/doctor/appointments/{id}/chat")
    public ChatDtos.Thread doctorThread(@AuthenticationPrincipal CurrentUser current, @PathVariable Long id) {
        return chatService.doctorThread(current.id(), id);
    }

    @PostMapping("/doctor/appointments/{id}/chat")
    public ChatDtos.Thread doctorSend(@AuthenticationPrincipal CurrentUser current, @PathVariable Long id,
                                      @Valid @RequestBody ChatDtos.SendRequest req) {
        return chatService.doctorSend(current.id(), id, req.body());
    }
}
