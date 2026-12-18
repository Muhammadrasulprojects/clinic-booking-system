package uz.klinika.notification;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import uz.klinika.common.I18n;
import uz.klinika.config.AppProperties;

@Slf4j
@Service
@RequiredArgsConstructor
public class MailService {

    /** Emaili yo'q bemorlar uchun ichki, mavjud bo'lmagan manzil qo'shimchasi. */
    public static final String LOCAL_EMAIL_SUFFIX = "@baxamed.local";

    private final AppProperties props;
    /** 16.9: SMTP sozlamasi .env dan yoki admin panelidan (Tizim → Email). */
    private final MailSettingsService settings;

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

    /**
     * Ro'yxatdan o'tish: emailni tasdiqlash kodi. 16.9: fonda emas, darhol yuboriladi. Xat ketmasa, foydalanuvchi
     * "kod yubordik" deb aldanib kutib qolmaydi: xato qaytadi (503), ro'yxatdan o'tish bekor bo'ladi, admin esa
     * sababini "Tizim" sahifasida va Telegram'da ko'radi.
     */
    public boolean sendVerificationCode(String to, String name, String lang, String code) {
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
        return trySend(to, I18n.pick(lang, "BaxaMed: tasdiqlash kodi " + code, "BaxaMed: код подтверждения " + code,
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

    /** Xat ketmasa ham asosiy ish (qabul, eslatma) to'xtamaydi: sabab admin sahifasida va xatolar jurnalida. */
    private void deliver(String to, String subject, String body, String kind) {
        if (to == null || to.endsWith(LOCAL_EMAIL_SUFFIX)) {
            return; // registratura emailsiz yaratgan bemor: xat yuboriladigan manzil yo'q
        }
        if (!settings.ready()) {
            log.info("Xat yuborish o'chirilgan: {} -> {}", kind, to);
            return;
        }
        try {
            settings.send(to, subject, body);
            settings.recordSuccess();
            log.info("Xat yuborildi: {} -> {}", kind, to);
        } catch (Exception ex) {
            settings.recordFailure(kind, ex);
        }
    }

    /**
     * Tasdiqlash kodi uchun (16.10): yuborilsa true. Pochta serveri ishlamasa false qaytadi (xato emas): ro'yxatdan
     * o'tish to'xtab qolmaydi, sabab esa admin sahifasida va xatolar jurnalida. Manzilni server rad etsa (bunday
     * email yo'q), bu bemorning xatosi: forma email maydoni ostida aytadi.
     */
    private boolean trySend(String to, String subject, String body, String kind) {
        if (!settings.ready()) return false;
        try {
            settings.send(to, subject, body);
            settings.recordSuccess();
            log.info("Xat yuborildi: {} -> {}", kind, to);
            return true;
        } catch (Exception ex) {
            MailErrors.Diagnosis d = settings.recordFailure(kind, ex);
            if ("RECIPIENT".equals(d.category())) {
                throw new uz.klinika.common.FieldException("email", "Bu email manziliga xat yuborib bo'lmadi. Manzil to'g'ri yozilganini tekshiring");
            }
            return false;
        }
    }
}
