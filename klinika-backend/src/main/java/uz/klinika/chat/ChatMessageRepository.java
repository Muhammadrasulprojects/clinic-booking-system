package uz.klinika.chat;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;

public interface ChatMessageRepository extends JpaRepository<ChatMessage, Long> {

    @Query("select m from ChatMessage m where m.appointmentId = :appointmentId order by m.id")
    List<ChatMessage> findThread(@Param("appointmentId") Long appointmentId);

    @Query("select count(m) from ChatMessage m where m.appointmentId = :appointmentId and m.fromDoctor = :fromDoctor and m.readAt is null")
    long countUnread(@Param("appointmentId") Long appointmentId, @Param("fromDoctor") boolean fromDoctor);

    /** O'qilmagan xabarlarni o'qilgan deb belgilaydi (faqat qarshi tomonning xabarlari). */
    @Modifying(flushAutomatically = true)
    @Query("update ChatMessage m set m.readAt = :now where m.appointmentId = :appointmentId and m.fromDoctor = :fromDoctor and m.readAt is null")
    int markRead(@Param("appointmentId") Long appointmentId, @Param("fromDoctor") boolean fromDoctor, @Param("now") LocalDateTime now);

    /** Bemor uchun: shifokordan o'qilmagan xabarlar, qabul kesimida. [appointmentId, soni] */
    @Query("""
            select m.appointmentId, count(m) from ChatMessage m
             where m.fromDoctor = true and m.readAt is null
               and m.appointmentId in (select a.id from Appointment a where a.patient.id = :patientId)
             group by m.appointmentId
            """)
    List<Object[]> unreadForPatient(@Param("patientId") Long patientId);

    /** Shifokor uchun: bemordan o'qilmagan xabarlar. */
    @Query("""
            select m.appointmentId, count(m) from ChatMessage m
             where m.fromDoctor = false and m.readAt is null
               and m.appointmentId in (select a.id from Appointment a where a.doctor.id = :doctorId)
             group by m.appointmentId
            """)
    List<Object[]> unreadForDoctor(@Param("doctorId") Long doctorId);
}
