package uz.klinika.changerequest;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface ChangeRequestRepository extends JpaRepository<ChangeRequest, Long> {

    @Query("select r from ChangeRequest r join fetch r.doctor d join fetch d.user where r.id = :id")
    Optional<ChangeRequest> findWithDoctorById(@Param("id") Long id);

    @Query("""
            select r from ChangeRequest r join fetch r.doctor d join fetch d.user u
             where (:status is null or r.status = :status) and u.demo = false
             order by case when r.status = uz.klinika.changerequest.RequestStatus.PENDING then 0 else 1 end, r.createdAt desc
            """)
    List<ChangeRequest> findByStatus(@Param("status") RequestStatus status, Pageable page);

    @Query("select r from ChangeRequest r join fetch r.doctor d join fetch d.user where d.id = :doctorId order by r.createdAt desc")
    List<ChangeRequest> findByDoctor(@Param("doctorId") Long doctorId, Pageable page);

    @Query("select r from ChangeRequest r where r.doctor.id = :doctorId and r.type = :type and r.status = uz.klinika.changerequest.RequestStatus.PENDING")
    List<ChangeRequest> findPending(@Param("doctorId") Long doctorId, @Param("type") RequestType type);

    long countByStatus(RequestStatus status);

    /** Admin "So'rovlar" belgisi: faqat haqiqiy shifokorlar so'rovlari (demo so'rovlar avtomatik hal bo'ladi). */
    @Query("select count(r) from ChangeRequest r where r.status = :status and r.doctor.user.demo = false")
    long countRealByStatus(@Param("status") RequestStatus status);
}
