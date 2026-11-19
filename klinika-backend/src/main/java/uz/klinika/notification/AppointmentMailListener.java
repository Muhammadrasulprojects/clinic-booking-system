package uz.klinika.notification;

import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import uz.klinika.telegram.TelegramNotifier;

/**
 * Xabar faqat tranzaksiya muvaffaqiyatli tugagandan keyin (AFTER_COMMIT) va alohida oqimda (@Async) yuboriladi.
 * Shuning uchun: band qilish bekor bo'lsa, xabar ketmaydi; pochta yoki Telegram sekin bo'lsa, foydalanuvchi kutmaydi.
 * Har bir kanal mustaqil: biri ishlamasa, ikkinchisi baribir yuboradi.
 */
@Component
@RequiredArgsConstructor
public class AppointmentMailListener {

    private final MailService mailService;
    private final TelegramNotifier telegramNotifier;

    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onAppointmentEvent(AppointmentMailEvent event) {
        mailService.send(event);
        telegramNotifier.send(event);
    }

    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onWaitlistNotice(WaitlistNoticeEvent event) {
        mailService.send(event);
        telegramNotifier.send(event);
    }

    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onPatientNotice(PatientNoticeEvent event) {
        mailService.send(event);
        telegramNotifier.send(event);
    }
}
