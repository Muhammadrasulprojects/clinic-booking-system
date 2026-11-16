package uz.klinika.catalog;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface MedicalServiceRepository extends JpaRepository<MedicalService, Long> {

    List<MedicalService> findByDoctorIdAndActiveTrueOrderByIdAsc(Long doctorId);

    List<MedicalService> findByDoctorIdOrderByIdAsc(Long doctorId);
}
