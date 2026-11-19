package uz.klinika.medication;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;

public interface MedicationPlanRepository extends JpaRepository<MedicationPlan, Long> {

    String DETAILS = "select p from MedicationPlan p join fetch p.patient left join fetch p.familyMember ";

    @Modifying(flushAutomatically = true, clearAutomatically = false)
    @Query("delete from MedicationPlan p where p.recordId = :recordId")
    void deleteByRecord(@Param("recordId") Long recordId);

    @Query(DETAILS + "where p.patient.id = :patientId and p.endDate >= :since order by p.endDate, p.id")
    List<MedicationPlan> findForPatient(@Param("patientId") Long patientId, @Param("since") LocalDate since);

    @Query(DETAILS + "where p.enabled = true and p.startDate <= :today and p.endDate >= :today")
    List<MedicationPlan> findActive(@Param("today") LocalDate today);
}
