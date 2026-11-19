package uz.klinika.telegram;

import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import uz.klinika.security.CurrentUser;

@RestController
@RequestMapping("/api/me/telegram")
@RequiredArgsConstructor
public class TelegramController {

    private final TelegramService telegramService;

    @GetMapping
    public TelegramStatus status(@AuthenticationPrincipal CurrentUser current) {
        return telegramService.status(current.id());
    }

    /** Bir martalik ulash havolasini yaratadi (15 daqiqa amal qiladi). */
    @PostMapping("/link")
    public TelegramStatus link(@AuthenticationPrincipal CurrentUser current) {
        return telegramService.createLink(current.id());
    }

    @DeleteMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void unlink(@AuthenticationPrincipal CurrentUser current) {
        telegramService.unlink(current.id());
    }
}
