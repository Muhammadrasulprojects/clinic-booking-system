package uz.klinika.notification;

import uz.klinika.common.I18n;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

import static uz.klinika.common.I18n.pick;

/** Xabarnoma matnlari uch tilda (o'zbek, rus, ingliz). Email ham, Telegram ham shu yerdan oladi. */
public final class NotificationTexts {

    private static final String[] MONTHS_UZ = {"yanvar", "fevral", "mart", "aprel", "may", "iyun", "iyul",
            "avgust", "sentabr", "oktabr", "noyabr", "dekabr"};
    private static final String[] MONTHS_RU = {"января", "февраля", "марта", "апреля", "мая", "июня", "июля",
            "августа", "сентября", "октября", "ноября", "декабря"};
    private static final String[] MONTHS_EN = {"January", "February", "March", "April", "May", "June", "July",
            "August", "September", "October", "November", "December"};
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm", Locale.ROOT);

    private NotificationTexts() {
    }

    public static String day(LocalDate d, String lang) {
        int m = d.getMonthValue() - 1;
        return pick(lang,
                d.getDayOfMonth() + "-" + MONTHS_UZ[m],
                d.getDayOfMonth() + " " + MONTHS_RU[m],
                d.getDayOfMonth() + " " + MONTHS_EN[m]);
    }

    public static String when(LocalDateTime t, String lang) {
        return day(t.toLocalDate(), lang) + ", " + TIME.format(t);
    }

    public static String subject(AppointmentMailEvent e) {
        String l = e.lang();
        String title = switch (e.type()) {
            case BOOKED -> pick(l, "Qabulga yozildingiz", "Вы записаны на приём", "You are booked");
            case CONFIRMED -> pick(l, "Qabulingiz tasdiqlandi", "Приём подтверждён", "Appointment confirmed");
            case RESCHEDULED -> pick(l, "Qabul vaqti o'zgardi", "Время приёма изменено", "Appointment time changed");
            case CANCELLED -> pick(l, "Qabul bekor qilindi", "Приём отменён", "Appointment cancelled");
            case CANCELLED_BY_CLINIC -> pick(l, "Qabulingiz bekor qilindi: shifokor ishlamaydi",
                    "Приём отменён: врач не работает", "Appointment cancelled: the doctor is not working");
            case REMINDER -> pick(l, "Eslatma: qabulingiz bor", "Напоминание: у вас приём", "Reminder: upcoming appointment");
        };
        return title + ", " + when(e.startAt(), l);
    }

    public static String main(AppointmentMailEvent e) {
        String l = e.lang();
        return switch (e.type()) {
            case BOOKED -> pick(l, "Siz qabulga yozildingiz. Shifokor qabulni tez orada tasdiqlaydi.",
                    "Вы записаны на приём. Врач скоро подтвердит запись.",
                    "You are booked. The doctor will confirm the appointment shortly.");
            case CONFIRMED -> pick(l, "Qabulingiz tasdiqlandi. Sizni kutamiz.",
                    "Ваш приём подтверждён. Ждём вас.",
                    "Your appointment is confirmed. We look forward to seeing you.");
            case RESCHEDULED -> pick(l, "Qabulingiz yangi vaqtga ko'chirildi. Shifokor uni qayta tasdiqlaydi.",
                    "Приём перенесён на новое время. Врач подтвердит его повторно.",
                    "Your appointment was moved to a new time. The doctor will confirm it again.");
            case CANCELLED -> pick(l, "Qabulingiz bekor qilindi.", "Ваш приём отменён.", "Your appointment has been cancelled.");
            case CANCELLED_BY_CLINIC -> pick(l,
                    "Afsuski, shifokor bu kuni ishlamaydi va qabulingiz bekor qilindi. Iltimos, boshqa vaqtga yoziling.",
                    "К сожалению, врач в этот день не работает, и приём отменён. Пожалуйста, запишитесь на другое время.",
                    "Unfortunately, the doctor is not working that day and your appointment was cancelled. Please book another time.");
            case REMINDER -> pick(l,
                    "Qabulingiz yaqinlashayotganini eslatamiz. Rejangiz o'zgargan bo'lsa, qabulni ko'chiring yoki bekor qiling.",
                    "Напоминаем о предстоящем приёме. Если планы изменились, перенесите или отмените запись.",
                    "This is a reminder of your upcoming appointment. If your plans have changed, please reschedule or cancel.");
        };
    }

    /** Shifokor, vaqt va (bo'lsa) oila a'zosi qatorlari. */
    public static String details(AppointmentMailEvent e) {
        String l = e.lang();
        StringBuilder sb = new StringBuilder();
        if (e.personName() != null) {
            sb.append(pick(l, "Bemor: ", "Пациент: ", "Patient: ")).append(e.personName()).append('\n');
        }
        sb.append(pick(l, "Shifokor: ", "Врач: ", "Doctor: ")).append(e.doctorName())
                .append(" (").append(specialty(e.specialtyName(), l)).append(")\n");
        sb.append(pick(l, "Vaqt: ", "Время: ", "Time: ")).append(when(e.startAt(), l));
        return sb.toString();
    }

    public static String greeting(String name, String lang) {
        return pick(lang, "Assalomu alaykum, ", "Здравствуйте, ", "Hello, ") + name + "!";
    }

    public static String signature(String lang) {
        return pick(lang, "Hurmat bilan,\nBaxaMed klinikasi", "С уважением,\nКлиника BaxaMed", "Best regards,\nBaxaMed clinic");
    }

    public static String waitlistSubject(WaitlistNoticeEvent e) {
        return pick(e.lang(), "Vaqt bo'shadi: ", "Освободилось время: ", "A time slot opened: ")
                + e.doctorName() + ", " + day(e.date(), e.lang());
    }

    public static String waitlistMain(WaitlistNoticeEvent e) {
        String l = e.lang();
        String d = day(e.date(), l);
        return pick(l,
                e.doctorName() + " qabulida " + d + " kuni vaqt bo'shadi. "
                        + "Xabar kutish ro'yxatidagi barcha bemorlarga yuborildi, shuning uchun tezroq yoziling.",
                "У врача " + e.doctorName() + " на " + d + " освободилось время. "
                        + "Сообщение получили все, кто в листе ожидания, поэтому запишитесь как можно скорее.",
                "A time slot opened with " + e.doctorName() + " on " + d + ". "
                        + "Everyone on the waitlist got this message, so book as soon as possible.");
    }

    /** Boshlang'ich mutaxassislik nomlari tarjimasi; admin qo'shgan nomlar o'zgarmaydi. */
    public static String specialty(String name, String lang) {
        if (name == null) return null;
        String[] t = switch (name) {
            case "Terapevt" -> new String[]{"Терапевт", "General practitioner"};
            case "Kardiolog" -> new String[]{"Кардиолог", "Cardiologist"};
            case "Stomatolog" -> new String[]{"Стоматолог", "Dentist"};
            case "Nevrolog" -> new String[]{"Невролог", "Neurologist"};
            case "Pediatr" -> new String[]{"Педиатр", "Pediatrician"};
            case "Dermatolog" -> new String[]{"Дерматолог", "Dermatologist"};
            case "Oftalmolog" -> new String[]{"Офтальмолог", "Ophthalmologist"};
            default -> null;
        };
        return t == null ? name : pick(lang, name, t[0], t[1]);
    }
}
