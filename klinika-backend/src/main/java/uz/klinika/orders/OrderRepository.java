package uz.klinika.orders;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface OrderRepository extends JpaRepository<ClinicalOrder, Long> {

    String DETAILS = """
            select o from ClinicalOrder o
              join fetch o.appointment a
              join fetch o.patient
              left join fetch o.familyMember
              join fetch o.doctor d
              join fetch d.user
              left join fetch o.targetSpecialty
            """;

    @Query(DETAILS + " where o.id = :id")
    Optional<ClinicalOrder> findDetailedById(@Param("id") Long id);

    @Query(DETAILS + " where a.id = :appointmentId order by o.createdAt desc")
    List<ClinicalOrder> findForAppointment(@Param("appointmentId") Long appointmentId);

    @Query(DETAILS + " where o.patient.id = :patientId order by o.createdAt desc")
    List<ClinicalOrder> findForPatient(@Param("patientId") Long patientId);

    /** Laborant navbati: bajarilmagan tahlil buyurtmalari, eskisi birinchi. */
    @Query(DETAILS + " where o.kind = uz.klinika.orders.OrderKind.LAB and o.status in "
            + "(uz.klinika.orders.OrderStatus.ORDERED, uz.klinika.orders.OrderStatus.IN_PROGRESS) "
            + "and o.patient.demo = :demo order by o.createdAt asc")
    List<ClinicalOrder> findLabQueue(@Param("demo") boolean demo);

    /** Oxirgi bajarilgan tahlillar (laborant tarixi). */
    @Query(DETAILS + " where o.kind = uz.klinika.orders.OrderKind.LAB and o.status = uz.klinika.orders.OrderStatus.DONE "
            + "and o.patient.demo = :demo order by o.doneAt desc")
    List<ClinicalOrder> findLabDone(@Param("demo") boolean demo, Pageable pageable);

    /** 16.11: oxirgi bekor qilingan tahlillar (laborant tarixi). */
    @Query(DETAILS + " where o.kind = uz.klinika.orders.OrderKind.LAB and o.status = uz.klinika.orders.OrderStatus.CANCELLED "
            + "and o.patient.demo = :demo order by coalesce(o.cancelledAt, o.createdAt) desc")
    List<ClinicalOrder> findLabCancelled(@Param("demo") boolean demo, Pageable pageable);
}
