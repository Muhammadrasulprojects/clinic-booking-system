package uz.klinika.catalog;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;

public interface MedicalServiceRepository extends JpaRepository<MedicalService, Long> {

    List<MedicalService> findByDoctorIdAndActiveTrueOrderByIdAsc(Long doctorId);

    List<MedicalService> findByDoctorIdOrderByIdAsc(Long doctorId);

    /** Katalog sahifasi uchun: shifokor ismi va mutaxassisligi bilan, bitta so'rovda. */
    @EntityGraph(attributePaths = {"doctor", "doctor.user", "doctor.specialty"})
    List<MedicalService> findByCatalogIdIn(Collection<Long> catalogIds);

    @EntityGraph(attributePaths = {"doctor", "doctor.user", "doctor.specialty"})
    List<MedicalService> findByCatalogId(Long catalogId);

    long countByCatalogId(Long catalogId);
}
