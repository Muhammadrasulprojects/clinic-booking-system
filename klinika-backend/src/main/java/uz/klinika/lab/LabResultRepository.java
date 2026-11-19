package uz.klinika.lab;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface LabResultRepository extends JpaRepository<LabResult, Long> {

    @Query("""
            select l from LabResult l
            join fetch l.patient
            left join fetch l.familyMember
            where l.patient.id = :patientId
            order by l.createdAt desc
            """)
    List<LabResult> findByPatient(@Param("patientId") Long patientId);

    @Query("""
            select l from LabResult l
            join fetch l.patient
            left join fetch l.familyMember
            where l.id = :id
            """)
    Optional<LabResult> findDetailedById(@Param("id") Long id);
}
