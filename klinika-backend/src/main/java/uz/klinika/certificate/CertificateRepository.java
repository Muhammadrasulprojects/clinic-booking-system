package uz.klinika.certificate;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface CertificateRepository extends JpaRepository<Certificate, Long> {

    @Query("select c from Certificate c where c.patientId = :patientId order by c.issuedAt desc")
    List<Certificate> findForPatient(@Param("patientId") Long patientId);

    @Query("select c from Certificate c where c.appointmentId = :appointmentId order by c.issuedAt desc")
    List<Certificate> findForAppointment(@Param("appointmentId") Long appointmentId);

    Optional<Certificate> findByToken(String token);
}
