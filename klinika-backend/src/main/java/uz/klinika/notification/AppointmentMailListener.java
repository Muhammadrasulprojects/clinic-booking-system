package uz.klinika.notification;

import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Xat faqat tranzaksiya muvaffaqiyatli tugagandan keyin (AFTER_COMMIT) va alohida oqimda (@Async) yuboriladi.
 * Shuning uchun: band qilish bekor bo'lsa, xat ketmaydi; pochta serveri sekin bo'lsa, foydalanuvchi kutmaydi.
 */
@Component
@RequiredArgsConstructor
public class AppointmentMailListener {

    private final MailService mailService;

    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onAppointmentEvent(AppointmentMailEvent event) {
        mailService.send(event);
    }
}
