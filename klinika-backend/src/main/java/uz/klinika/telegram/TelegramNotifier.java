package uz.klinika.telegram;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import uz.klinika.common.I18n;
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

    /** Qabul xabari tugmalari bilan (16.7): bir bosishda qabullar ro'yxati, navbat yoki qayta yozilish. */
    public void send(AppointmentMailEvent e) {
        if (e.chatId() == null) return;
        String l = e.lang();
        BotReply.Builder b = BotReply.builder()
                .line("<b>" + BotReply.h(NotificationTexts.subject(e)) + "</b>")
                .line("")
                .line(BotReply.h(NotificationTexts.main(e)))
                .line("")
                .line(BotReply.h(NotificationTexts.details(e)));
        boolean cancelled = e.type() == uz.klinika.notification.MailType.CANCELLED
                || e.type() == uz.klinika.notification.MailType.CANCELLED_BY_CLINIC;
        if (cancelled) {
            b.row(BotReply.Button.act(I18n.pick(l, "➕ Boshqa vaqtga yozilish", "➕ Записаться на другое время", "➕ Book another time"), "b"));
        } else {
            b.row(BotReply.Button.act(I18n.pick(l, "🗓 Qabullarim", "🗓 Мои приёмы", "🗓 My visits"), "a"),
                    BotReply.Button.act(I18n.pick(l, "🎫 Navbatim", "🎫 Моя очередь", "🎫 My queue"), "q"));
        }
        if (!client.send(e.chatId(), b.build())) {
            client.sendMessage(e.chatId(),
                    NotificationTexts.subject(e) + "\n\n" + NotificationTexts.main(e) + "\n\n" + NotificationTexts.details(e));
        }
    }

    public void send(WaitlistNoticeEvent e) {
        if (e.chatId() == null) return;
        client.sendMessage(e.chatId(),
                NotificationTexts.waitlistSubject(e) + "\n\n" + NotificationTexts.waitlistMain(e) + "\n\n"
                        + props.mail().siteUrl() + "/doctors/" + e.doctorId());
    }

    public void send(PatientNoticeEvent e) {
        if (e.chatId() == null) return;
        if (e.action() == null) {
            client.sendMessage(e.chatId(), e.subject() + "\n\n" + e.text() + "\n\n" + props.mail().siteUrl() + e.path());
            return;
        }
        // 16.12: bir bosishli amal (masalan, dori eslatmasida "✅ Ichdim") — saytga kirish shart emas
        String l = e.lang();
        BotReply.Builder b = BotReply.builder()
                .line("<b>" + BotReply.h(e.subject()) + "</b>")
                .line("")
                .line(BotReply.h(e.text()));
        if (e.action().startsWith("mt:")) {
            b.row(BotReply.Button.act(I18n.pick(l, "✅ Ichdim", "✅ Принял(а)", "✅ Taken"), e.action()),
                    BotReply.Button.act(I18n.pick(l, "💊 Bugungi dorilar", "💊 Лекарства на сегодня", "💊 Today's medicines"), "md"));
        }
        client.send(e.chatId(), b.build());
    }
}
