package uz.klinika.stock;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import uz.klinika.record.PrescriptionItem;

import java.time.LocalDateTime;
import java.util.List;

/** Retseptda ombor mahsulotiga bog'langan bandlar: nima berilishi kerak. */
public interface PrescribedStockRepository extends JpaRepository<PrescriptionItem, Long> {

    /** [appointmentId, stockItemId, kerakli miqdor] — bitta qabul uchun. */
    @Query("""
            select p.record.appointment.id, p.stockItemId, sum(p.quantity) from PrescriptionItem p
             where p.stockItemId is not null and p.record.appointment.id = :appointmentId
             group by p.record.appointment.id, p.stockItemId
            """)
    List<Object[]> needsFor(@Param("appointmentId") Long appointmentId);

    /** [appointmentId, stockItemId, kerakli miqdor] — berilgan sanadan keyingi, bekor qilinmagan qabullar. */
    @Query("""
            select p.record.appointment.id, p.stockItemId, sum(p.quantity) from PrescriptionItem p
             where p.stockItemId is not null and p.record.appointment.startAt >= :since
               and p.record.appointment.patient.demo = :demo
               and p.record.appointment.status not in (uz.klinika.appointment.AppointmentStatus.CANCELLED,
                                                       uz.klinika.appointment.AppointmentStatus.NO_SHOW)
             group by p.record.appointment.id, p.stockItemId
            """)
    List<Object[]> needsSince(@Param("since") LocalDateTime since, @Param("demo") boolean demo);
}
