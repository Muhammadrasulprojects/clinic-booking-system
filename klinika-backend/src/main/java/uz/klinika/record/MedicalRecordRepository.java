package uz.klinika.record;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface MedicalRecordRepository extends JpaRepository<MedicalRecord, Long> {

    @Query("""
            select r from MedicalRecord r
            join fetch r.appointment a
            left join fetch a.familyMember
            join fetch r.patient
            join fetch r.doctor d
            join fetch d.user
            join fetch d.specialty
            where a.id = :appointmentId
            """)
    Optional<MedicalRecord> findDetailedByAppointmentId(@Param("appointmentId") Long appointmentId);

    /** Bemorning barcha tibbiy yozuvlari, eng yangi tashrif birinchi. */
    @Query("""
            select r from MedicalRecord r
            join fetch r.appointment a
            left join fetch a.familyMember
            join fetch r.patient
            join fetch r.doctor d
            join fetch d.user
            join fetch d.specialty
            where r.patient.id = :patientId
            order by a.startAt desc
            """)
    List<MedicalRecord> findDetailedByPatientId(@Param("patientId") Long patientId);

    /** Berilgan qabullardan qaysilarida tibbiy yozuv bor (ro'yxatlar uchun bitta so'rov). */
    @Query("select r.appointment.id from MedicalRecord r where r.appointment.id in :appointmentIds")
    List<Long> appointmentIdsWithRecord(@Param("appointmentIds") Collection<Long> appointmentIds);
}
