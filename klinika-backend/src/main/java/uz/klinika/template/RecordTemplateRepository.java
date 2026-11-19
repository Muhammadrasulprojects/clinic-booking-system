package uz.klinika.template;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface RecordTemplateRepository extends JpaRepository<RecordTemplate, Long> {

    @Query("select t from RecordTemplate t where t.doctorId = :doctorId order by lower(t.name)")
    List<RecordTemplate> findForDoctor(@Param("doctorId") Long doctorId);

    @Query("select t from RecordTemplate t where t.doctorId = :doctorId and lower(t.name) = lower(:name)")
    Optional<RecordTemplate> findByDoctorAndName(@Param("doctorId") Long doctorId, @Param("name") String name);
}
