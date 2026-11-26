package uz.klinika.chat;

import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import uz.klinika.appointment.Appointment;
import uz.klinika.appointment.AppointmentRepository;
import uz.klinika.appointment.AppointmentStatus;
import uz.klinika.common.BadRequestException;
import uz.klinika.common.NotFoundException;
import uz.klinika.doctor.DoctorRepository;
import uz.klinika.notification.Notices;
import uz.klinika.live.LiveEvents;
import uz.klinika.live.LiveMessage;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Bemor va shifokor yozishmasi, qabul doirasida: "dorani qanday ichay?", "tahlil natijasi normalmi?".
 * Yozish qabul bekor qilinmagan bo'lsa va qabul boshlanganidan 7 kun o'tmagan bo'lsa mumkin.
 * Bu shoshilinch yordam kanali emas — bemorga shunday deb ko'rsatiladi.
 * Shifokor yozganda bemorga xabarnoma ketadi (o'qilmagan xabar bo'lsa, takror yuborilmaydi).
 */
@Service
@RequiredArgsConstructor
public class ChatService {

    static final int WINDOW_DAYS = 7;

    private final ChatMessageRepository messageRepository;
    private final AppointmentRepository appointmentRepository;
    private final DoctorRepository doctorRepository;
    private final ApplicationEventPublisher events;
    private final Clock clock;

    // ---------- Bemor ----------

    @Transactional
    public ChatDtos.Thread patientThread(Long patientId, Long appointmentId) {
        Appointment a = patientAppointment(patientId, appointmentId);
        messageRepository.markRead(appointmentId, true, LocalDateTime.now(clock));
        return thread(a, a.getDoctor().getUser().getFullName(), false);
    }

    @Transactional
    public ChatDtos.Thread patientSend(Long patientId, Long appointmentId, String body) {
        Appointment a = patientAppointment(patientId, appointmentId);
        assertOpen(a);
        save(a, patientId, false, body);
        return thread(a, a.getDoctor().getUser().getFullName(), false);
    }

    @Transactional(readOnly = true)
    public List<ChatDtos.Unread> patientUnread(Long patientId) {
        return toUnread(messageRepository.unreadForPatient(patientId));
    }

    // ---------- Shifokor ----------

    @Transactional
    public ChatDtos.Thread doctorThread(Long doctorUserId, Long appointmentId) {
        Appointment a = doctorAppointment(doctorUserId, appointmentId);
        messageRepository.markRead(appointmentId, false, LocalDateTime.now(clock));
        return thread(a, a.getPersonName(), true);
    }

    @Transactional
    public ChatDtos.Thread doctorSend(Long doctorUserId, Long appointmentId, String body) {
        Appointment a = doctorAppointment(doctorUserId, appointmentId);
        assertOpen(a);
        // Bemorda o'qilmagan xabar turgan bo'lsa, yana xabarnoma yubormaymiz
        boolean notify = messageRepository.countUnread(appointmentId, true) == 0;
        save(a, doctorUserId, true, body);
        if (notify) {
            events.publishEvent(Notices.chatMessage(a.getPatient(), a.getDoctor().getUser().getFullName()));
        }
        return thread(a, a.getPersonName(), true);
    }

    @Transactional(readOnly = true)
    public List<ChatDtos.Unread> doctorUnread(Long doctorUserId) {
        Long doctorId = doctorRepository.findByUserId(doctorUserId)
                .orElseThrow(() -> new NotFoundException("Shifokor profili topilmadi")).getId();
        return toUnread(messageRepository.unreadForDoctor(doctorId));
    }

    // ---------- Yordamchilar ----------

    private void save(Appointment a, Long senderId, boolean fromDoctor, String body) {
        ChatMessage m = new ChatMessage();
        m.setAppointmentId(a.getId());
        m.setSenderId(senderId);
        m.setFromDoctor(fromDoctor);
        m.setBody(body.trim());
        m.setCreatedAt(LocalDateTime.now(clock));
        messageRepository.saveAndFlush(m);
        // Suhbat oynasi ochiq bo'lsa, xabar darhol ko'rinadi (faqat shu ikki kishiga)
        LiveEvents.publish(new LiveMessage(LiveMessage.CHAT, Set.of(),
                Set.of(a.getPatient().getId(), a.getDoctor().getUser().getId()), Map.of("appointmentId", a.getId())));
    }

    private ChatDtos.Thread thread(Appointment a, String withName, boolean asDoctor) {
        List<ChatDtos.Message> messages = messageRepository.findThread(a.getId()).stream()
                .map(m -> new ChatDtos.Message(m.getId(), m.isFromDoctor(), m.isFromDoctor() == asDoctor, m.getBody(),
                        m.getCreatedAt(), m.getReadAt() != null))
                .toList();
        return new ChatDtos.Thread(a.getId(), withName, isOpen(a), closesAt(a), messages);
    }

    private boolean isOpen(Appointment a) {
        boolean statusOk = a.getStatus() != AppointmentStatus.CANCELLED && a.getStatus() != AppointmentStatus.NO_SHOW;
        return statusOk && LocalDateTime.now(clock).isBefore(closesAt(a));
    }

    private static LocalDateTime closesAt(Appointment a) {
        return a.getStartAt().plusDays(WINDOW_DAYS);
    }

    private void assertOpen(Appointment a) {
        if (!isOpen(a)) {
            throw new BadRequestException("Bu qabul bo'yicha yozishma yopilgan (qabuldan keyin " + WINDOW_DAYS
                    + " kun ichida yozish mumkin)");
        }
    }

    private Appointment patientAppointment(Long patientId, Long appointmentId) {
        return appointmentRepository.findWithDetailsById(appointmentId)
                .filter(a -> a.getPatient().getId().equals(patientId))
                .orElseThrow(() -> new NotFoundException("Qabul topilmadi"));
    }

    private Appointment doctorAppointment(Long doctorUserId, Long appointmentId) {
        return appointmentRepository.findWithDetailsById(appointmentId)
                .filter(a -> a.getDoctor().getUser().getId().equals(doctorUserId))
                .orElseThrow(() -> new NotFoundException("Qabul topilmadi"));
    }

    private static List<ChatDtos.Unread> toUnread(List<Object[]> rows) {
        return rows.stream().map(r -> new ChatDtos.Unread((Long) r[0], (Long) r[1])).toList();
    }
}
