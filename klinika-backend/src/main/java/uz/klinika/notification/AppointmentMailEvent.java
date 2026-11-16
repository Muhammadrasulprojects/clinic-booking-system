package uz.klinika.notification;

import uz.klinika.appointment.Appointment;

import java.time.LocalDateTime;

/**
 * Xat uchun kerakli ma'lumotlarning nusxasi. Entity emas, oddiy qiymatlar saqlanadi:
 * xat tranzaksiya tugagandan keyin boshqa oqimda yuboriladi, u yerda bazaga murojaat qilmaymiz.
 */
public record AppointmentMailEvent(
        MailType type,
        String to,
        String patientName,
        String doctorName,
        String specialtyName,
        LocalDateTime startAt
) {
    public static AppointmentMailEvent of(MailType type, Appointment a) {
        return new AppointmentMailEvent(
                type,
                a.getPatient().getEmail(),
                a.getPatient().getFullName(),
                a.getDoctor().getUser().getFullName(),
                a.getDoctor().getSpecialty().getName(),
                a.getStartAt());
    }
}
