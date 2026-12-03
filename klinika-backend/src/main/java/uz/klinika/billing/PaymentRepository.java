package uz.klinika.billing;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public interface PaymentRepository extends JpaRepository<Payment, Long> {

    @Query("select p from Payment p where p.invoice.id = :invoiceId order by p.paidAt, p.id")
    List<Payment> findForInvoice(@Param("invoiceId") Long invoiceId);

    /** [from, to) oralig'ida qabul qilingan to'lovlar, mijoz ismi bilan. */
    @Query("""
            select p from Payment p
              join fetch p.invoice i
              join fetch i.patient
              join fetch i.appointment a
              left join fetch a.familyMember
             where p.paidAt >= :from and p.paidAt < :to
               and i.patient.demo = :demo
             order by p.paidAt desc, p.id desc
            """)
    List<Payment> findBetween(@Param("from") LocalDateTime from, @Param("to") LocalDateTime to,
                              @Param("demo") boolean demo);

    /** Smena bo'yicha to'lov turlari kesimida: [method, summa (qaytarishlar ayirilgan), soni]. */
    @Query("select p.method, coalesce(sum(p.amount), 0), count(p) from Payment p where p.shiftId = :shiftId group by p.method")
    List<Object[]> totalsByMethod(@Param("shiftId") Long shiftId);

    @Query("select coalesce(sum(p.amount), 0) from Payment p where p.shiftId = :shiftId and p.amount < 0")
    BigDecimal refundsOfShift(@Param("shiftId") Long shiftId);

    @Query("""
            select p from Payment p
              join fetch p.invoice i
              join fetch i.appointment a
              left join fetch a.familyMember
              join fetch i.patient
             where p.shiftId = :shiftId order by p.paidAt, p.id
            """)
    List<Payment> findForShift(@Param("shiftId") Long shiftId);
}
