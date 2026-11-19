package uz.klinika.telegram;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import uz.klinika.config.AppProperties;
import uz.klinika.notification.AppointmentMailEvent;
import uz.klinika.notification.NotificationTexts;
import uz.klinika.notification.PatientNoticeEvent;
import uz.klinika.notification.WaitlistNoticeEvent;

/** Qabul bo'yicha xabarnomalarni Telegram'ga yuboradi (foydalanuvchi botni ulagan bo'lsa). */
@Component
@RequiredArgsConstructor
public class TelegramNotifier {

    private final TelegramClient client;
    private final AppProperties props;

    public void send(AppointmentMailEvent e) {
        if (e.chatId() == null) return;
        client.sendMessage(e.chatId(),
                NotificationTexts.subject(e) + "\n\n" + NotificationTexts.main(e) + "\n\n" + NotificationTexts.details(e));
    }

    public void send(WaitlistNoticeEvent e) {
        if (e.chatId() == null) return;
        client.sendMessage(e.chatId(),
                NotificationTexts.waitlistSubject(e) + "\n\n" + NotificationTexts.waitlistMain(e) + "\n\n"
                        + props.mail().siteUrl() + "/doctors/" + e.doctorId());
    }

    public void send(PatientNoticeEvent e) {
        if (e.chatId() == null) return;
        client.sendMessage(e.chatId(), e.subject() + "\n\n" + e.text() + "\n\n" + props.mail().siteUrl() + e.path());
    }
}
