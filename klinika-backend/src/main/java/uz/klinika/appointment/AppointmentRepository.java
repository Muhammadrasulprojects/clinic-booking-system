package uz.klinika.appointment;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface AppointmentRepository extends JpaRepository<Appointment, Long>, JpaSpecificationExecutor<Appointment> {

    // Javobda bemor, shifokor va mutaxassislik nomi kerak: barchasini bitta so'rovda yuklaymiz
    @EntityGraph(attributePaths = {"patient", "doctor", "doctor.user", "doctor.specialty"})
    Optional<Appointment> findWithDetailsById(Long id);

    @EntityGraph(attributePaths = {"patient", "doctor", "doctor.user", "doctor.specialty"})
    Page<Appointment> findByPatientIdAndStartAtGreaterThanEqual(Long patientId, LocalDateTime from, Pageable pageable);

    @EntityGraph(attributePaths = {"patient", "doctor", "doctor.user", "doctor.specialty"})
    Page<Appointment> findByPatientIdAndStartAtLessThan(Long patientId, LocalDateTime before, Pageable pageable);

    @EntityGraph(attributePaths = {"patient", "doctor", "doctor.user", "doctor.specialty"})
    List<Appointment> findByDoctorIdAndStartAtGreaterThanEqualAndStartAtLessThanOrderByStartAtAsc(
            Long doctorId, LocalDateTime from, LocalDateTime to);

    @Override
    @EntityGraph(attributePaths = {"patient", "doctor", "doctor.user", "doctor.specialty"})
    Page<Appointment> findAll(Specification<Appointment> spec, Pageable pageable);

    /** Shifokorning [from, to) oralig'i bilan kesishadigan, bekor qilinmagan qabullari. */
    @Query("""
            select a from Appointment a
            where a.doctor.id = :doctorId
              and a.status <> uz.klinika.appointment.AppointmentStatus.CANCELLED
              and a.startAt < :to and a.endAt > :from
            """)
    List<Appointment> findActiveOverlapping(@Param("doctorId") Long doctorId,
                                            @Param("from") LocalDateTime from,
                                            @Param("to") LocalDateTime to);

    /** Bemorning shu vaqtda boshqa (istalgan shifokorda) faol qabuli bormi. */
    @Query("""
            select count(a) > 0 from Appointment a
            where a.patient.id = :patientId
              and a.status in (uz.klinika.appointment.AppointmentStatus.PENDING,
                               uz.klinika.appointment.AppointmentStatus.CONFIRMED)
              and a.startAt < :to and a.endAt > :from
            """)
    boolean patientHasOverlap(@Param("patientId") Long patientId,
                              @Param("from") LocalDateTime from,
                              @Param("to") LocalDateTime to);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            update Appointment a
            set a.status = uz.klinika.appointment.AppointmentStatus.CANCELLED
            where a.doctor.id = :doctorId
              and a.startAt > :now
              and a.status in (uz.klinika.appointment.AppointmentStatus.PENDING,
                               uz.klinika.appointment.AppointmentStatus.CONFIRMED)
            """)
    int cancelFutureForDoctor(@Param("doctorId") Long doctorId, @Param("now") LocalDateTime now);
}
