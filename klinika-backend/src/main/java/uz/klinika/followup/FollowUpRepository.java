package uz.klinika.followup;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface FollowUpRepository extends JpaRepository<FollowUp, Long> {

    String DETAILS = """
            select f from FollowUp f
              join fetch f.appointment a
              join fetch f.patient
              left join fetch f.familyMember
              join fetch f.doctor d
              join fetch d.user
              join fetch d.specialty
            """;

    @Query("select f from FollowUp f where f.appointment.id = :appointmentId")
    Optional<FollowUp> findByAppointment(@Param("appointmentId") Long appointmentId);

    @Query(DETAILS + " where d.id = :doctorId and f.dueDate >= :from order by f.dueDate asc")
    List<FollowUp> findForDoctor(@Param("doctorId") Long doctorId, @Param("from") LocalDate from);

    @Query(DETAILS + " where f.patient.id = :patientId and f.dueDate >= :from order by f.dueDate asc")
    List<FollowUp> findForPatient(@Param("patientId") Long patientId, @Param("from") LocalDate from);

    /** Eslatish vaqti kelganlar: muddatiga `until` kun qolgan yoki o'tib ketgan (lekin juda eski emas). */
    @Query(DETAILS + " where f.remindedAt is null and f.dueDate <= :until and f.dueDate >= :since")
    List<FollowUp> findDueForReminder(@Param("since") LocalDate since, @Param("until") LocalDate until);
}
