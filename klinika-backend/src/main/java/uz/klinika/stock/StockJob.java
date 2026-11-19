package uz.klinika.stock;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Har kuni ertalab muddati o'tgan partiyalarni avtomatik hisobdan chiqaradi. */
@Component
@RequiredArgsConstructor
@Slf4j
public class StockJob {

    private final StockService stockService;

    @Scheduled(cron = "0 15 6 * * *", zone = "Asia/Tashkent")
    public void writeOffExpired() {
        try {
            int n = stockService.writeOffExpired();
            if (n > 0) {
                log.info("Muddati o'tgan {} ta partiya avtomatik hisobdan chiqarildi", n);
            }
        } catch (RuntimeException e) {
            log.warn("Muddati o'tgan partiyalarni hisobdan chiqarish bajarilmadi", e);
        }
    }
}
