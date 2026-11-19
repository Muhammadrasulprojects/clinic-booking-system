package uz.klinika.waitlist;

import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/** Bekor qilish tranzaksiyasi tugagandan keyin, alohida oqimda kutayotganlarga xabar beradi. */
@Component
@RequiredArgsConstructor
public class WaitlistListener {

    private final WaitlistService waitlistService;

    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onSlotFreed(SlotFreedEvent event) {
        waitlistService.notifyFreed(event.doctorId(), event.date());
    }
}
