package uz.klinika.notification;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.scheduling.annotation.Async;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;
import uz.klinika.common.I18n;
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
        String l = e.lang();
        String body = NotificationTexts.greeting(e.patientName(), e.lang()) + "\n\n"
                + NotificationTexts.main(e) + "\n\n"
                + NotificationTexts.details(e) + "\n\n"
                + I18n.pick(l, "Qabullaringiz: ", "Ваши записи: ", "Your appointments: ") + props.mail().siteUrl() + "/my/appointments\n\n"
                + NotificationTexts.signature(e.lang()) + "\n";
        deliver(e.to(), NotificationTexts.subject(e), body, e.type().name());
    }

    public void send(WaitlistNoticeEvent e) {
        String l = e.lang();
        String body = NotificationTexts.greeting(e.patientName(), e.lang()) + "\n\n"
                + NotificationTexts.waitlistMain(e) + "\n\n"
                + I18n.pick(l, "Yozilish: ", "Записаться: ", "Book: ") + props.mail().siteUrl() + "/doctors/" + e.doctorId() + "\n\n"
                + NotificationTexts.signature(e.lang()) + "\n";
        deliver(e.to(), NotificationTexts.waitlistSubject(e), body, "WAITLIST");
    }

    public void send(PatientNoticeEvent e) {
        if (e.to() == null) {
            return; // faqat Telegram orqali ketadigan xabar (masalan, dori eslatmasi)
        }
        String l = e.lang();
        String body = NotificationTexts.greeting(e.patientName(), e.lang()) + "\n\n"
                + e.text() + "\n\n"
                + I18n.pick(l, "Ochish: ", "Открыть: ", "Open: ") + props.mail().siteUrl() + e.path() + "\n\n"
                + NotificationTexts.signature(e.lang()) + "\n";
        deliver(e.to(), e.subject(), body, "NOTICE");
    }

    /** Parolni tiklash havolasi. Async: javob vaqti akkaunt bor-yo'qligini oshkor qilmasin. */
    @Async
    public void sendPasswordReset(String to, String name, String lang, String link) {
        String body = NotificationTexts.greeting(name, lang) + "\n\n"
                + I18n.pick(lang,
                "Parolni tiklash so'raldi. Yangi parol o'rnatish uchun havolani oching (30 daqiqa amal qiladi):",
                "Запрошено восстановление пароля. Откройте ссылку, чтобы задать новый пароль (действует 30 минут):",
                "A password reset was requested. Open the link to set a new password (valid for 30 minutes):")
                + "\n" + link + "\n\n"
                + I18n.pick(lang,
                "Agar buni siz so'ramagan bo'lsangiz, xatni e'tiborsiz qoldiring: parolingiz o'zgarmaydi.",
                "Если вы этого не запрашивали, просто проигнорируйте письмо: пароль не изменится.",
                "If you did not request this, ignore this email: your password will not change.")
                + "\n\n" + NotificationTexts.signature(lang) + "\n";
        deliver(to, I18n.pick(lang, "BaxaMed: parolni tiklash", "BaxaMed: восстановление пароля", "BaxaMed: password reset"),
                body, "PASSWORD_RESET");
    }

    /** Ro'yxatdan o'tish: emailni tasdiqlash kodi. Kutib turilmaydi (foydalanuvchi sahifada kodni kutadi). */
    @Async
    public void sendVerificationCode(String to, String name, String lang, String code) {
        String body = NotificationTexts.greeting(name, lang) + "\n\n"
                + I18n.pick(lang,
                "BaxaMed klinikasida ro'yxatdan o'tishni yakunlash uchun tasdiqlash kodi:",
                "Код подтверждения для завершения регистрации в клинике BaxaMed:",
                "Your confirmation code to finish signing up at BaxaMed clinic:")
                + "\n\n    " + code + "\n\n"
                + I18n.pick(lang,
                "Kod 15 daqiqa amal qiladi. Uni hech kimga aytmang: klinika xodimlari kodni so'ramaydi.\nAgar siz ro'yxatdan o'tmagan bo'lsangiz, xatni e'tiborsiz qoldiring.",
                "Код действует 15 минут. Никому его не сообщайте: сотрудники клиники не спрашивают код.\nЕсли вы не регистрировались, просто проигнорируйте письмо.",
                "The code is valid for 15 minutes. Do not share it: clinic staff never ask for it.\nIf you did not sign up, ignore this email.")
                + "\n\n" + NotificationTexts.signature(lang) + "\n";
        deliver(to, I18n.pick(lang, "BaxaMed: tasdiqlash kodi " + code, "BaxaMed: код подтверждения " + code,
                "BaxaMed: confirmation code " + code), body, "EMAIL_VERIFY");
    }

    /** Hisobga yangi qurilmadan kirildi yoki 2FA o'zgardi: egasi bilmasa, darhol choralar ko'radi. */
    @Async
    public void sendSecurityNotice(String to, String name, String lang, String text) {
        String body = NotificationTexts.greeting(name, lang) + "\n\n" + text + "\n\n"
                + I18n.pick(lang,
                "Agar bu siz bo'lmasangiz, parolni almashtiring va profilda \"Barcha qurilmalardan chiqish\" tugmasini bosing: ",
                "Если это были не вы, смените пароль и нажмите в профиле «Выйти на всех устройствах»: ",
                "If this wasn't you, change your password and click \"Sign out everywhere\" in your profile: ")
                + props.mail().siteUrl() + "/profile\n\n" + NotificationTexts.signature(lang) + "\n";
        deliver(to, I18n.pick(lang, "BaxaMed: hisob xavfsizligi", "BaxaMed: безопасность аккаунта", "BaxaMed: account security"),
                body, "SECURITY");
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
