package uz.klinika.notification;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/** Xabarnoma matnlari ikki tilda. Email ham, Telegram ham shu yerdan oladi. */
public final class NotificationTexts {

    private static final String[] MONTHS_UZ = {"yanvar", "fevral", "mart", "aprel", "may", "iyun", "iyul",
            "avgust", "sentabr", "oktabr", "noyabr", "dekabr"};
    private static final String[] MONTHS_RU = {"января", "февраля", "марта", "апреля", "мая", "июня", "июля",
            "августа", "сентября", "октября", "ноября", "декабря"};
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm", Locale.ROOT);

    private NotificationTexts() {
    }

    public static boolean ru(String lang) {
        return "ru".equals(lang);
    }

    public static String day(LocalDate d, String lang) {
        return ru(lang)
                ? d.getDayOfMonth() + " " + MONTHS_RU[d.getMonthValue() - 1]
                : d.getDayOfMonth() + "-" + MONTHS_UZ[d.getMonthValue() - 1];
    }

    public static String when(LocalDateTime t, String lang) {
        return day(t.toLocalDate(), lang) + ", " + TIME.format(t);
    }

    public static String subject(AppointmentMailEvent e) {
        boolean ru = ru(e.lang());
        String title = switch (e.type()) {
            case BOOKED -> ru ? "Вы записаны на приём" : "Qabulga yozildingiz";
            case CONFIRMED -> ru ? "Приём подтверждён" : "Qabulingiz tasdiqlandi";
            case RESCHEDULED -> ru ? "Время приёма изменено" : "Qabul vaqti o'zgardi";
            case CANCELLED -> ru ? "Приём отменён" : "Qabul bekor qilindi";
            case CANCELLED_BY_CLINIC -> ru ? "Приём отменён: врач не работает"
                    : "Qabulingiz bekor qilindi: shifokor ishlamaydi";
            case REMINDER -> ru ? "Напоминание: у вас приём" : "Eslatma: qabulingiz bor";
        };
        return title + ", " + when(e.startAt(), e.lang());
    }

    public static String main(AppointmentMailEvent e) {
        boolean ru = ru(e.lang());
        return switch (e.type()) {
            case BOOKED -> ru ? "Вы записаны на приём. Врач скоро подтвердит запись."
                    : "Siz qabulga yozildingiz. Shifokor qabulni tez orada tasdiqlaydi.";
            case CONFIRMED -> ru ? "Ваш приём подтверждён. Ждём вас."
                    : "Qabulingiz tasdiqlandi. Sizni kutamiz.";
            case RESCHEDULED -> ru ? "Приём перенесён на новое время. Врач подтвердит его повторно."
                    : "Qabulingiz yangi vaqtga ko'chirildi. Shifokor uni qayta tasdiqlaydi.";
            case CANCELLED -> ru ? "Ваш приём отменён." : "Qabulingiz bekor qilindi.";
            case CANCELLED_BY_CLINIC -> ru
                    ? "К сожалению, врач в этот день не работает, и приём отменён. Пожалуйста, запишитесь на другое время."
                    : "Afsuski, shifokor bu kuni ishlamaydi va qabulingiz bekor qilindi. Iltimos, boshqa vaqtga yoziling.";
            case REMINDER -> ru
                    ? "Напоминаем о предстоящем приёме. Если планы изменились, перенесите или отмените запись."
                    : "Qabulingiz yaqinlashayotganini eslatamiz. Rejangiz o'zgargan bo'lsa, qabulni ko'chiring yoki bekor qiling.";
        };
    }

    /** Shifokor, vaqt va (bo'lsa) oila a'zosi qatorlari. */
    public static String details(AppointmentMailEvent e) {
        boolean ru = ru(e.lang());
        StringBuilder sb = new StringBuilder();
        if (e.personName() != null) {
            sb.append(ru ? "Пациент: " : "Bemor: ").append(e.personName()).append('\n');
        }
        sb.append(ru ? "Врач: " : "Shifokor: ").append(e.doctorName()).append(" (").append(e.specialtyName()).append(")\n");
        sb.append(ru ? "Время: " : "Vaqt: ").append(when(e.startAt(), e.lang()));
        return sb.toString();
    }

    public static String greeting(String name, String lang) {
        return ru(lang) ? "Здравствуйте, " + name + "!" : "Assalomu alaykum, " + name + "!";
    }

    public static String signature(String lang) {
        return ru(lang) ? "С уважением,\nКлиника BaxaMed" : "Hurmat bilan,\nBaxaMed klinikasi";
    }

    public static String waitlistSubject(WaitlistNoticeEvent e) {
        return ru(e.lang())
                ? "Освободилось время: " + e.doctorName() + ", " + day(e.date(), e.lang())
                : "Vaqt bo'shadi: " + e.doctorName() + ", " + day(e.date(), e.lang());
    }

    public static String waitlistMain(WaitlistNoticeEvent e) {
        return ru(e.lang())
                ? "У врача " + e.doctorName() + " на " + day(e.date(), e.lang()) + " освободилось время. "
                + "Сообщение получили все, кто в листе ожидания, поэтому запишитесь как можно скорее."
                : e.doctorName() + " qabulida " + day(e.date(), e.lang()) + " kuni vaqt bo'shadi. "
                + "Xabar kutish ro'yxatidagi barcha bemorlarga yuborildi, shuning uchun tezroq yoziling.";
    }
}
