package uz.klinika.waitlist;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface WaitlistRepository extends JpaRepository<WaitlistEntry, Long> {

    Optional<WaitlistEntry> findByPatientIdAndDoctorIdAndWantedDateAndStatus(
            Long patientId, Long doctorId, LocalDate wantedDate, WaitlistStatus status);

    /** Bemorning hali o'tib ketmagan kutishlari. */
    @Query("""
            select w from WaitlistEntry w
            join fetch w.doctor d
            join fetch d.user
            join fetch d.specialty
            where w.patient.id = :patientId
              and w.status = uz.klinika.waitlist.WaitlistStatus.ACTIVE
              and w.wantedDate >= :today
            order by w.wantedDate
            """)
    List<WaitlistEntry> findActiveForPatient(@Param("patientId") Long patientId, @Param("today") LocalDate today);

    /** Shifokorning shu kunini kutayotganlar, navbat tartibida. */
    @Query("""
            select w from WaitlistEntry w
            join fetch w.patient
            join fetch w.doctor d
            join fetch d.user
            where d.id = :doctorId
              and w.wantedDate = :date
              and w.status = uz.klinika.waitlist.WaitlistStatus.ACTIVE
            order by w.createdAt
            """)
    List<WaitlistEntry> findWaiting(@Param("doctorId") Long doctorId, @Param("date") LocalDate date);
}
