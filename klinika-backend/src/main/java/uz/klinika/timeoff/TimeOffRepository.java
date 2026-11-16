package uz.klinika.timeoff;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;

public interface TimeOffRepository extends JpaRepository<TimeOff, Long> {

    /** Hali tugamagan davrlar (bugun va kelajak). */
    List<TimeOff> findByDoctorIdAndEndDateGreaterThanEqualOrderByStartDateAsc(Long doctorId, LocalDate today);

    /** Shifokor shu sanada ishlamaydimi. */
    @Query("""
            select count(t) > 0 from TimeOff t
            where t.doctor.id = :doctorId and t.startDate <= :date and t.endDate >= :date
            """)
    boolean isOff(@Param("doctorId") Long doctorId, @Param("date") LocalDate date);

    /** [start, end] oralig'i shifokorning boshqa davri bilan kesishadimi. */
    @Query("""
            select count(t) > 0 from TimeOff t
            where t.doctor.id = :doctorId and t.startDate <= :end and t.endDate >= :start
            """)
    boolean overlaps(@Param("doctorId") Long doctorId, @Param("start") LocalDate start, @Param("end") LocalDate end);
}
