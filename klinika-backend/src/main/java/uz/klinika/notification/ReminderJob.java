package uz.klinika.notification;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import uz.klinika.appointment.Appointment;
import uz.klinika.appointment.AppointmentRepository;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Har 10 daqiqada: keyingi 24 soat ichida boshlanadigan, hali eslatilmagan faol qabullarga eslatma yuboradi.
 * reminder_sent_at ustuni bir qabulga ikki marta xat ketmasligini kafolatlaydi.
 * Bir nechta server nusxasi bo'lsa, ShedLock kabi qulf kerak bo'ladi.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ReminderJob {

    private final AppointmentRepository appointmentRepository;
    private final ApplicationEventPublisher events;
    private final Clock clock;

    @Scheduled(fixedDelayString = "PT10M", initialDelayString = "PT1M")
    @Transactional
    public void sendReminders() {
        LocalDateTime now = LocalDateTime.now(clock);
        List<Appointment> due = appointmentRepository.findDueReminders(now, now.plusHours(24));
        for (Appointment a : due) {
            a.setReminderSentAt(now);
            events.publishEvent(AppointmentMailEvent.of(MailType.REMINDER, a));
        }
        if (!due.isEmpty()) {
            log.info("{} ta qabulga eslatma navbatga qo'yildi", due.size());
        }
    }
}
