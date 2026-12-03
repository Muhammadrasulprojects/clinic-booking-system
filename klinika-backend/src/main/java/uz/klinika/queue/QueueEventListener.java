package uz.klinika.queue;

import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Navbat faqat o'zgarish bazaga yozilgandan keyin (AFTER_COMMIT) ekranlarga yuboriladi,
 * aks holda ekran hali saqlanmagan yoki bekor bo'lgan holatni ko'rsatib qo'yishi mumkin.
 */
@Component
@RequiredArgsConstructor
public class QueueEventListener {

    private final QueueService queueService;
    private final QueueBroadcaster broadcaster;

    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onQueueChanged(QueueChangedEvent event) {
        broadcaster.broadcast(queueService.board(false), queueService.board(true));
    }
}
