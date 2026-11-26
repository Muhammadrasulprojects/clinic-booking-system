package uz.klinika.live;

import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Xabarlarni faqat tranzaksiya muvaffaqiyatli tugagandan keyin yuboradi: aks holda brauzer hali saqlanmagan
 * yoki bekor bo'lgan holatni qayta yuklab qo'yishi mumkin. Bir tranzaksiyada bir xil xabarlar birlashtiriladi
 * (masalan, 10 ta dori berilsa ham "stock" bir marta ketadi).
 *
 * JPA entity listener Spring bean emas, shuning uchun statik kirish nuqtasi bor: LiveEvents.publish(...).
 */
@Component
public class LiveEvents {

    private static volatile LiveHub hub;

    public LiveEvents(LiveHub liveHub) {
        hub = liveHub;
    }

    public static void publish(LiveMessage message) {
        LiveHub target = hub;
        if (target == null) return; // ilova hali to'liq ishga tushmagan (yoki unit test)
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            target.publish(message);
            return;
        }
        Batch batch = (Batch) TransactionSynchronizationManager.getResource(Batch.class);
        if (batch == null) {
            batch = new Batch(target);
            TransactionSynchronizationManager.bindResource(Batch.class, batch);
            TransactionSynchronizationManager.registerSynchronization(batch);
        }
        batch.messages.putIfAbsent(message.key(), message);
    }

    private static final class Batch implements TransactionSynchronization {
        private final LiveHub hub;
        private final Map<String, LiveMessage> messages = new LinkedHashMap<>();

        private Batch(LiveHub hub) {
            this.hub = hub;
        }

        @Override
        public void afterCompletion(int status) {
            TransactionSynchronizationManager.unbindResourceIfPossible(Batch.class);
            if (status == STATUS_COMMITTED) messages.values().forEach(hub::publish);
        }
    }
}
