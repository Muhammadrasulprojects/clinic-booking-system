package uz.klinika.certificate;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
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

    /** Qisqartirilgan (bo'linib qolgan) havola uchun: kalit boshlanishi bo'yicha. */
    @Query("select c from Certificate c where c.token like concat(:prefix, '%')")
    List<Certificate> findByTokenPrefix(@Param("prefix") String prefix, Pageable pageable);

    /** Admin: shu dunyodagi ma'lumotnomalar, qidiruv raqam, ism yoki shifokor bo'yicha. */
    @Query("""
            select c from Certificate c
            where exists (select 1 from User u where u.id = c.patientId and u.demo = :demo)
              and (:q = '' or lower(c.number) like :q or lower(c.personName) like :q or lower(c.doctorName) like :q
                   or lower(c.title) like :q)
              and (:state = 'ALL' or (:state = 'REVOKED' and c.revokedAt is not null)
                   or (:state = 'ACTIVE' and c.revokedAt is null))
            order by c.issuedAt desc
            """)
    Page<Certificate> search(@Param("demo") boolean demo, @Param("q") String q, @Param("state") String state, Pageable pageable);
}
