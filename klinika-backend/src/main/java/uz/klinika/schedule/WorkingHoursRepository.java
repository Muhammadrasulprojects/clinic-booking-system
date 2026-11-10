package uz.klinika.schedule;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.DayOfWeek;
import java.util.List;
import java.util.Optional;

public interface WorkingHoursRepository extends JpaRepository<WorkingHours, Long> {

    List<WorkingHours> findByDoctorId(Long doctorId);

    Optional<WorkingHours> findByDoctorIdAndDayOfWeek(Long doctorId, DayOfWeek dayOfWeek);

    /**
     * Darhol bajariladigan bulk delete. Oddiy deleteAll() ishlatilsa, Hibernate avval INSERT,
     * keyin DELETE qilib, (doctor_id, day_of_week) unique cheklovi buziladi.
     */
    @Modifying(flushAutomatically = true)
    @Query("delete from WorkingHours w where w.doctor.id = :doctorId")
    void deleteAllByDoctorId(@Param("doctorId") Long doctorId);
}
