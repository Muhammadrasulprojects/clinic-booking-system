package uz.klinika.nps;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface NpsRepository extends JpaRepository<NpsResponse, Long> {

    @Query("select count(n) > 0 from NpsResponse n where n.appointmentId = :appointmentId")
    boolean existsForAppointment(@Param("appointmentId") Long appointmentId);

    @Query("select n.appointmentId from NpsResponse n where n.patientId = :patientId")
    List<Long> ratedAppointmentIds(@Param("patientId") Long patientId);
}
