package uz.klinika.labvalue;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface LabValueRepository extends JpaRepository<LabValue, Long> {

    @Query("select v from LabValue v where v.orderId = :orderId order by v.sortOrder, v.id")
    List<LabValue> findForOrder(@Param("orderId") Long orderId);

    @Modifying(flushAutomatically = true)
    @Query("delete from LabValue v where v.orderId = :orderId")
    void deleteForOrder(@Param("orderId") Long orderId);

    @Query("select v from LabValue v where v.patientId = :patientId order by v.name, v.measuredAt")
    List<LabValue> findForPatient(@Param("patientId") Long patientId);
}
