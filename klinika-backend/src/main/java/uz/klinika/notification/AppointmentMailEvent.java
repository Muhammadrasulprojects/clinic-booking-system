package uz.klinika.notification;

import uz.klinika.appointment.Appointment;
import uz.klinika.user.User;

import java.time.LocalDateTime;

/**
 * Xabarnoma (email va Telegram) uchun kerakli ma'lumotlarning nusxasi. Entity emas, oddiy qiymatlar saqlanadi:
 * xabar tranzaksiya tugagandan keyin boshqa oqimda yuboriladi, u yerda bazaga murojaat qilmaymiz.
 */
public record AppointmentMailEvent(
        MailType type,
        String to,
        Long chatId,           // Telegram chat (null = bog'lanmagan)
        String lang,           // "uz" yoki "ru"
        String patientName,    // akkaunt egasi: xabar unga yoziladi
        String personName,     // qabulga keladigan oila a'zosi (null = egasining o'zi)
        String doctorName,
        String specialtyName,
        LocalDateTime startAt
) {
    public static AppointmentMailEvent of(MailType type, Appointment a) {
        User owner = a.getPatient();
        return new AppointmentMailEvent(
                type,
                owner.getEmail(),
                owner.getTelegramChatId(),
                owner.getLang(),
                owner.getFullName(),
                a.getFamilyMember() == null ? null : a.getFamilyMember().getFullName(),
                a.getDoctor().getUser().getFullName(),
                a.getDoctor().getSpecialty().getName(),
                a.getStartAt());
    }
}
