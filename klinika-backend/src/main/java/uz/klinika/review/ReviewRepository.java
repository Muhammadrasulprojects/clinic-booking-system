package uz.klinika.review;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;

public interface ReviewRepository extends JpaRepository<Review, Long> {

    boolean existsByAppointmentId(Long appointmentId);

    @EntityGraph(attributePaths = {"patient"})
    Page<Review> findByDoctorId(Long doctorId, Pageable pageable);

    /** Har bir shifokor uchun [doctorId, o'rtacha baho, baholar soni]. Ro'yxat uchun bitta so'rov. */
    @Query("""
            select r.doctor.id, avg(r.rating), count(r) from Review r
            where r.doctor.id in :doctorIds
            group by r.doctor.id
            """)
    List<Object[]> summaries(@Param("doctorIds") Collection<Long> doctorIds);

    /** [appointmentId, baho] juftliklari. */
    @Query("select r.appointment.id, r.rating from Review r where r.appointment.id in :appointmentIds")
    List<Object[]> ratingsFor(@Param("appointmentIds") Collection<Long> appointmentIds);
}
