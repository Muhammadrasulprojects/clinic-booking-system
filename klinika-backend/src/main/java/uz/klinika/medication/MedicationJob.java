package uz.klinika.medication;

import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class MedicationJob {

    private final MedicationPlanService service;

    @Scheduled(cron = "0 */10 * * * *", zone = "Asia/Tashkent")
    public void run() {
        service.sendDue();
    }
}
