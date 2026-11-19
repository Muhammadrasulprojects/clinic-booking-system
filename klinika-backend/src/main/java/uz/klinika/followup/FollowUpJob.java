package uz.klinika.followup;

import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Har kuni ertalab 09:00 da qayta qabul eslatmalarini yuboradi. Server o'sha paytda o'chiq bo'lsa,
 * keyingi kuni yuboriladi (14 kungacha). Bir nechta server nusxasi bo'lsa, ShedLock kabi qulf kerak bo'ladi.
 */
@Component
@RequiredArgsConstructor
public class FollowUpJob {

    private final FollowUpService followUpService;

    @Scheduled(cron = "0 0 9 * * *", zone = "Asia/Tashkent")
    public void run() {
        followUpService.sendDueReminders();
    }
}
