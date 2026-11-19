package uz.klinika.doctor;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.Optional;

public interface DoctorRepository extends JpaRepository<Doctor, Long>, JpaSpecificationExecutor<Doctor> {

    /** user, specialty va room bitta so'rovda yuklanadi (N+1 muammosining oldini olish). */
    @Override
    @EntityGraph(attributePaths = {"user", "specialty", "room"})
    Page<Doctor> findAll(Specification<Doctor> spec, Pageable pageable);

    @EntityGraph(attributePaths = {"user", "specialty", "room"})
    Optional<Doctor> findWithDetailsById(Long id);

    @EntityGraph(attributePaths = {"user", "specialty", "room"})
    Optional<Doctor> findByUserId(Long userId);

    boolean existsBySpecialtyId(Long specialtyId);

    boolean existsByRoomId(Long roomId);
}
