package uz.klinika.notification;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;
import uz.klinika.config.AppProperties;

import java.time.format.DateTimeFormatter;
import java.util.Locale;

@Slf4j
@Service
@RequiredArgsConstructor
public class MailService {

    private static final String[] MONTHS = {"yanvar", "fevral", "mart", "aprel", "may", "iyun", "iyul",
            "avgust", "sentabr", "oktabr", "noyabr", "dekabr"};
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm", Locale.ROOT);

    /** Emaili yo'q bemorlar uchun ichki, mavjud bo'lmagan manzil qo'shimchasi. */
    public static final String LOCAL_EMAIL_SUFFIX = "@baxamed.local";

    private final JavaMailSender mailSender;
    private final AppProperties props;

    public void send(AppointmentMailEvent e) {
        if (e.to().endsWith(LOCAL_EMAIL_SUFFIX)) {
            return; // registratura emailsiz yaratgan bemor: xat yuboriladigan manzil yo'q
        }
        if (!props.mail().enabled()) {
            log.info("Xat yuborish o'chirilgan: {} -> {}", e.type(), e.to());
            return;
        }
        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(props.mail().from());
        message.setTo(e.to());
        message.setSubject(subject(e));
        message.setText(body(e));
        try {
            mailSender.send(message);
            log.info("Xat yuborildi: {} -> {}", e.type(), e.to());
        } catch (Exception ex) {
            // Xat yuborilmasa ham qabul bekor bo'lmasligi kerak: faqat log qilamiz
            log.warn("Xat yuborilmadi ({} -> {}): {}", e.type(), e.to(), ex.getMessage());
        }
    }

    private String subject(AppointmentMailEvent e) {
        return switch (e.type()) {
            case BOOKED -> "Qabulga yozildingiz";
            case CONFIRMED -> "Qabulingiz tasdiqlandi";
            case RESCHEDULED -> "Qabul vaqti o'zgardi";
            case CANCELLED -> "Qabul bekor qilindi";
            case CANCELLED_BY_CLINIC -> "Qabulingiz bekor qilindi: shifokor ishlamaydi";
            case REMINDER -> "Eslatma: ertaga qabulingiz bor";
        } + ", " + when(e);
    }

    private String body(AppointmentMailEvent e) {
        String main = switch (e.type()) {
            case BOOKED -> "Siz qabulga yozildingiz. Shifokor qabulni tez orada tasdiqlaydi.";
            case CONFIRMED -> "Shifokor qabulingizni tasdiqladi. Sizni kutamiz.";
            case RESCHEDULED -> "Qabulingiz yangi vaqtga ko'chirildi. Shifokor uni qayta tasdiqlaydi.";
            case CANCELLED -> "Qabulingiz bekor qilindi.";
            case CANCELLED_BY_CLINIC -> "Afsuski, shifokor bu kuni ishlamaydi va qabulingiz bekor qilindi. "
                    + "Iltimos, boshqa vaqtga yoziling.";
            case REMINDER -> "Ertaga qabulingiz borligini eslatamiz. Rejangiz o'zgargan bo'lsa, qabulni ko'chiring "
                    + "yoki bekor qiling.";
        };
        return """
                Assalomu alaykum, %s!

                %s

                Shifokor: %s (%s)
                Vaqt: %s

                Qabullaringiz: %s/my/appointments

                Hurmat bilan,
                BaxaMed klinikasi
                """.formatted(e.patientName(), main, e.doctorName(), e.specialtyName(), when(e),
                props.mail().siteUrl());
    }

    private static String when(AppointmentMailEvent e) {
        var t = e.startAt();
        return t.getDayOfMonth() + "-" + MONTHS[t.getMonthValue() - 1] + ", " + TIME.format(t);
    }
}
