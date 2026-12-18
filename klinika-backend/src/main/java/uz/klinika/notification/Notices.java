package uz.klinika.notification;

import uz.klinika.user.User;

import java.time.LocalDate;

import static uz.klinika.common.I18n.pick;

/** PatientNoticeEvent'larni qabul qiluvchining tilida (uz/ru/en) tayyorlaydi. */
public final class Notices {

    private Notices() {
    }

    private static String patientLabel(String l) {
        return pick(l, " (bemor: ", " (пациент: ", " (patient: ");
    }

    public static PatientNoticeEvent labReady(User patient, String personName, String orderTitle) {
        String l = patient.getLang();
        String who = personName != null ? patientLabel(l) + personName + ")" : "";
        String subject = pick(l, "Tahlil natijalari tayyor", "Результаты анализов готовы", "Your test results are ready");
        String text = pick(l, "Natijalar tayyor: ", "Результаты готовы: ", "Results are ready: ") + orderTitle + who + "\n"
                + pick(l, "Ularni \"Tibbiy karta\" bo'limida ko'rishingiz va yuklab olishingiz mumkin.",
                "Вы можете посмотреть и скачать их в разделе «Медкарта».",
                "You can view and download them in the \"Medical record\" section.");
        return new PatientNoticeEvent(patient.getEmail(), patient.getTelegramChatId(), l,
                patient.getFullName(), subject, text, "/my/records");
    }

    /** 16.11: laborant tahlil buyurtmasini bekor qildi (masalan, namuna yaroqsiz): bemorga sababi bilan. */
    public static PatientNoticeEvent labCancelled(User patient, String personName, String orderTitle, String reason) {
        String l = patient.getLang();
        String who = personName != null ? patientLabel(l) + personName + ")" : "";
        String subject = pick(l, "Tahlil buyurtmasi bekor qilindi", "Заказ анализа отменён", "Your lab order was cancelled");
        String text = pick(l, "Laboratoriya buyurtmani bekor qildi: ", "Лаборатория отменила заказ: ", "The lab cancelled the order: ")
                + orderTitle + who + "\n"
                + pick(l, "Sabab: ", "Причина: ", "Reason: ") + reason + "\n"
                + pick(l, "Savollar bo'lsa, klinikaga murojaat qiling yoki shifokoringizga yozing.",
                "Если есть вопросы, свяжитесь с клиникой или напишите врачу.",
                "If you have questions, contact the clinic or message your doctor.");
        return new PatientNoticeEvent(patient.getEmail(), patient.getTelegramChatId(), l,
                patient.getFullName(), subject, text, "/my/results");
    }

    public static PatientNoticeEvent followUp(User patient, String personName, String doctorName, LocalDate due,
                                              String note) {
        String l = patient.getLang();
        String subject = pick(l, "Qayta qabulga yozilish vaqti keldi", "Пора записаться на повторный приём",
                "Time to book your follow-up");
        String person = personName != null ? personName : patient.getFullName();
        String day = NotificationTexts.day(due, l);
        StringBuilder text = new StringBuilder(pick(l,
                "Shifokor " + doctorName + " qayta qabulga kelishni tavsiya qilgan: " + day + " (bemor: " + person + ").",
                "Врач " + doctorName + " рекомендовал повторный приём около " + day + " (пациент: " + person + ").",
                "Dr. " + doctorName + " recommended a follow-up around " + day + " (patient: " + person + ")."));
        if (note != null && !note.isBlank()) {
            text.append('\n').append(pick(l, "Shifokor izohi: ", "Комментарий врача: ", "Doctor's note: ")).append(note.trim());
        }
        text.append('\n').append(pick(l, "Qulay vaqtga saytdan yoziling.", "Запишитесь на удобное время в приложении.",
                "Book a convenient time on the website."));
        return new PatientNoticeEvent(patient.getEmail(), patient.getTelegramChatId(), l,
                patient.getFullName(), subject, text.toString(), "/my/appointments");
    }

    /** Dori ichish eslatmasi: faqat Telegram orqali (email: to == null). */
    public static PatientNoticeEvent medication(User patient, String personName, String drug, String dosage,
                                                String time) {
        return medication(patient, personName, drug, dosage, time, null);
    }

    /** action: Telegram'dagi "✅ Ichdim" tugmasi uchun (16.12), masalan "mt:12:20261217:0830". */
    public static PatientNoticeEvent medication(User patient, String personName, String drug, String dosage,
                                                String time, String action) {
        String l = patient.getLang();
        String subject = pick(l, "Dori ichish vaqti", "Время принять лекарство", "Time to take your medicine");
        StringBuilder text = new StringBuilder(time).append(" — ").append(drug);
        if (dosage != null && !dosage.isBlank()) {
            text.append(", ").append(dosage.trim());
        }
        if (personName != null) {
            text.append(patientLabel(l)).append(personName).append(")");
        }
        return new PatientNoticeEvent(null, patient.getTelegramChatId(), l,
                patient.getFullName(), subject, text.toString(), "/my/medications", action);
    }

    public static PatientNoticeEvent chatMessage(User patient, String doctorName) {
        String l = patient.getLang();
        String subject = pick(l, "Shifokordan yangi xabar", "Новое сообщение от врача", "New message from your doctor");
        String text = pick(l,
                "Shifokor " + doctorName + " qabul yozishmasida sizga javob yozdi.",
                "Врач " + doctorName + " ответил вам в чате приёма.",
                "Dr. " + doctorName + " replied to you in the appointment chat.");
        return new PatientNoticeEvent(patient.getEmail(), patient.getTelegramChatId(), l,
                patient.getFullName(), subject, text, "/my/appointments");
    }

    /** Shifokorga: jadval/ta'til so'rovi bo'yicha admin qarori. what: so'rov nomi (shifokor tilida). */
    public static PatientNoticeEvent requestDecision(User doctorUser, String what, boolean approved, String note) {
        String l = doctorUser.getLang();
        String subject = approved
                ? pick(l, "So'rovingiz tasdiqlandi", "Запрос одобрен", "Request approved")
                : pick(l, "So'rovingiz rad etildi", "Запрос отклонён", "Request rejected");
        StringBuilder text = new StringBuilder(what).append(": ")
                .append(approved ? pick(l, "tasdiqlandi", "одобрено", "approved") : pick(l, "rad etildi", "отклонено", "rejected"));
        if (note != null && !note.isBlank()) {
            text.append('\n').append(pick(l, "Izoh: ", "Комментарий: ", "Note: ")).append(note.trim());
        }
        return new PatientNoticeEvent(doctorUser.getEmail(), doctorUser.getTelegramChatId(), l,
                doctorUser.getFullName(), subject, text.toString(), "/doctor/schedule");
    }

    /** Bemorga: klinikadan erkin matnli xabar (CRM). Faqat Telegram (email: to == null). */
    public static PatientNoticeEvent clinicMessage(User patient, String text) {
        String l = patient.getLang();
        return new PatientNoticeEvent(null, patient.getTelegramChatId(), l, patient.getFullName(),
                pick(l, "Klinikadan xabar", "Сообщение от клиники", "Message from the clinic"), text, "/my/appointments");
    }

    public static PatientNoticeEvent referral(User patient, String personName, String doctorName, String specialty, String reason) {
        String l = patient.getLang();
        String subject = pick(l, "Mutaxassisga yo'llanma", "Направление к специалисту", "Referral to a specialist");
        String who = personName != null ? patientLabel(l) + personName + ")" : "";
        String spec = NotificationTexts.specialty(specialty, l);
        String text = pick(l,
                "Shifokor " + doctorName + " sizni mutaxassisga yo'naltirdi: " + spec + who + ".\nSabab: " + reason
                        + "\n\"Mening qabullarim\" bo'limida yoziling.",
                "Врач " + doctorName + " направил вас к специалисту: " + spec + who + ".\nПричина: " + reason
                        + "\nЗапишитесь в разделе «Мои записи».",
                "Dr. " + doctorName + " referred you to a specialist: " + spec + who + ".\nReason: " + reason
                        + "\nBook in the \"My appointments\" section.");
        return new PatientNoticeEvent(patient.getEmail(), patient.getTelegramChatId(), l,
                patient.getFullName(), subject, text, "/my/appointments");
    }
}
