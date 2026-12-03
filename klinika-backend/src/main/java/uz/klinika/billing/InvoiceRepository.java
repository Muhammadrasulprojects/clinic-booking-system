package uz.klinika.billing;

import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface InvoiceRepository extends JpaRepository<Invoice, Long> {

    String DETAILS = """
            select i from Invoice i
              join fetch i.patient
              join fetch i.doctor d
              join fetch d.user
              join fetch i.appointment a
              left join fetch a.familyMember
            """;

    @Query(DETAILS + " where i.id = :id")
    Optional<Invoice> findDetailedById(@Param("id") Long id);

    /** To'lov qabul qilishda bir vaqtda ikki to'lov summani oshirib yubormasligi uchun qator qulflanadi. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select i from Invoice i where i.id = :id")
    Optional<Invoice> lockById(@Param("id") Long id);

    @Query("select i from Invoice i where i.appointment.id = :appointmentId")
    Optional<Invoice> findByAppointment(@Param("appointmentId") Long appointmentId);

    /** Qabul vaqti [from, to) oralig'ida bo'lgan qabullarning hisoblari. */
    @Query(DETAILS + " where a.startAt >= :from and a.startAt < :to and i.patient.demo = :demo order by a.startAt")
    List<Invoice> findForDay(@Param("from") LocalDateTime from, @Param("to") LocalDateTime to, @Param("demo") boolean demo);

    @Query(DETAILS + " where i.status in (uz.klinika.billing.InvoiceStatus.UNPAID, uz.klinika.billing.InvoiceStatus.PARTIAL)"
            + " and i.patient.demo = :demo order by i.createdAt desc")
    List<Invoice> findDebts(@Param("demo") boolean demo, Pageable pageable);

    @Query(DETAILS + " where i.patient.id = :patientId and i.status <> uz.klinika.billing.InvoiceStatus.CANCELLED"
            + " order by i.createdAt desc")
    List<Invoice> findForPatient(@Param("patientId") Long patientId);
}
