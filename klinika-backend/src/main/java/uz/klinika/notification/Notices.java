package uz.klinika.notification;

import uz.klinika.user.User;

import java.time.LocalDate;

/** PatientNoticeEvent'larni ikki tilda tayyorlaydi. */
public final class Notices {

    private Notices() {
    }

    public static PatientNoticeEvent labReady(User patient, String personName, String orderTitle) {
        boolean ru = NotificationTexts.ru(patient.getLang());
        String who = personName != null ? (ru ? " (пациент: " : " (bemor: ") + personName + ")" : "";
        String subject = ru ? "Результаты анализов готовы" : "Tahlil natijalari tayyor";
        String text = (ru ? "Результаты готовы: " : "Natijalar tayyor: ") + orderTitle + who + "\n"
                + (ru ? "Вы можете посмотреть и скачать их в разделе «Медкарта»."
                : "Ularni \"Tibbiy karta\" bo'limida ko'rishingiz va yuklab olishingiz mumkin.");
        return new PatientNoticeEvent(patient.getEmail(), patient.getTelegramChatId(), patient.getLang(),
                patient.getFullName(), subject, text, "/my/records");
    }

    public static PatientNoticeEvent followUp(User patient, String personName, String doctorName, LocalDate due,
                                              String note) {
        boolean ru = NotificationTexts.ru(patient.getLang());
        String lang = patient.getLang();
        String subject = ru ? "Пора записаться на повторный приём" : "Qayta qabulga yozilish vaqti keldi";
        StringBuilder text = new StringBuilder();
        text.append(ru ? "Врач " : "Shifokor ").append(doctorName)
                .append(ru ? " рекомендовал повторный приём" : " qayta qabulga kelishni tavsiya qilgan")
                .append(ru ? " около " : ": ").append(NotificationTexts.day(due, lang))
                .append(ru ? " (пациент: " : " (bemor: ").append(personName != null ? personName : patient.getFullName())
                .append(").");
        if (note != null && !note.isBlank()) {
            text.append('\n').append(ru ? "Комментарий врача: " : "Shifokor izohi: ").append(note.trim());
        }
        text.append('\n').append(ru ? "Запишитесь на удобное время в приложении." : "Qulay vaqtga saytdan yoziling.");
        return new PatientNoticeEvent(patient.getEmail(), patient.getTelegramChatId(), lang,
                patient.getFullName(), subject, text.toString(), "/my/appointments");
    }

    /** Dori ichish eslatmasi: faqat Telegram orqali (email: to == null). */
    public static PatientNoticeEvent medication(User patient, String personName, String drug, String dosage,
                                                String time) {
        boolean ru = NotificationTexts.ru(patient.getLang());
        String subject = ru ? "Время принять лекарство" : "Dori ichish vaqti";
        StringBuilder text = new StringBuilder(time).append(" — ").append(drug);
        if (dosage != null && !dosage.isBlank()) {
            text.append(", ").append(dosage.trim());
        }
        if (personName != null) {
            text.append(ru ? " (пациент: " : " (bemor: ").append(personName).append(")");
        }
        return new PatientNoticeEvent(null, patient.getTelegramChatId(), patient.getLang(),
                patient.getFullName(), subject, text.toString(), "/my/medications");
    }

    public static PatientNoticeEvent chatMessage(User patient, String doctorName) {
        boolean ru = NotificationTexts.ru(patient.getLang());
        String subject = ru ? "Новое сообщение от врача" : "Shifokordan yangi xabar";
        String text = (ru ? "Врач " : "Shifokor ") + doctorName
                + (ru ? " ответил вам в чате приёма." : " qabul yozishmasida sizga javob yozdi.");
        return new PatientNoticeEvent(patient.getEmail(), patient.getTelegramChatId(), patient.getLang(),
                patient.getFullName(), subject, text, "/my/appointments");
    }
}
