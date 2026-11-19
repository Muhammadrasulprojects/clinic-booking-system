package uz.klinika.notification;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;
import uz.klinika.config.AppProperties;

@Slf4j
@Service
@RequiredArgsConstructor
public class MailService {

    /** Emaili yo'q bemorlar uchun ichki, mavjud bo'lmagan manzil qo'shimchasi. */
    public static final String LOCAL_EMAIL_SUFFIX = "@baxamed.local";

    private final JavaMailSender mailSender;
    private final AppProperties props;

    public void send(AppointmentMailEvent e) {
        boolean ru = NotificationTexts.ru(e.lang());
        String body = NotificationTexts.greeting(e.patientName(), e.lang()) + "\n\n"
                + NotificationTexts.main(e) + "\n\n"
                + NotificationTexts.details(e) + "\n\n"
                + (ru ? "Ваши записи: " : "Qabullaringiz: ") + props.mail().siteUrl() + "/my/appointments\n\n"
                + NotificationTexts.signature(e.lang()) + "\n";
        deliver(e.to(), NotificationTexts.subject(e), body, e.type().name());
    }

    public void send(WaitlistNoticeEvent e) {
        boolean ru = NotificationTexts.ru(e.lang());
        String body = NotificationTexts.greeting(e.patientName(), e.lang()) + "\n\n"
                + NotificationTexts.waitlistMain(e) + "\n\n"
                + (ru ? "Записаться: " : "Yozilish: ") + props.mail().siteUrl() + "/doctors/" + e.doctorId() + "\n\n"
                + NotificationTexts.signature(e.lang()) + "\n";
        deliver(e.to(), NotificationTexts.waitlistSubject(e), body, "WAITLIST");
    }

    public void send(PatientNoticeEvent e) {
        if (e.to() == null) {
            return; // faqat Telegram orqali ketadigan xabar (masalan, dori eslatmasi)
        }
        boolean ru = NotificationTexts.ru(e.lang());
        String body = NotificationTexts.greeting(e.patientName(), e.lang()) + "\n\n"
                + e.text() + "\n\n"
                + (ru ? "Открыть: " : "Ochish: ") + props.mail().siteUrl() + e.path() + "\n\n"
                + NotificationTexts.signature(e.lang()) + "\n";
        deliver(e.to(), e.subject(), body, "NOTICE");
    }

    private void deliver(String to, String subject, String body, String kind) {
        if (to.endsWith(LOCAL_EMAIL_SUFFIX)) {
            return; // registratura emailsiz yaratgan bemor: xat yuboriladigan manzil yo'q
        }
        if (!props.mail().enabled()) {
            log.info("Xat yuborish o'chirilgan: {} -> {}", kind, to);
            return;
        }
        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(props.mail().from());
        message.setTo(to);
        message.setSubject(subject);
        message.setText(body);
        try {
            mailSender.send(message);
            log.info("Xat yuborildi: {} -> {}", kind, to);
        } catch (Exception ex) {
            // Xat yuborilmasa ham qabul bekor bo'lmasligi kerak: faqat log qilamiz
            log.warn("Xat yuborilmadi ({} -> {}): {}", kind, to, ex.getMessage());
        }
    }
}
