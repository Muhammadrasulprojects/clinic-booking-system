package uz.klinika.billing;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import jakarta.persistence.LockModeType;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface CashShiftRepository extends JpaRepository<CashShift, Long> {

    @Query("select s from CashShift s where s.cashierId = :cashierId and s.status = uz.klinika.billing.ShiftStatus.OPEN")
    Optional<CashShift> findOpen(@Param("cashierId") Long cashierId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from CashShift s where s.id = :id")
    Optional<CashShift> lockById(@Param("id") Long id);

    /** demo: faqat demo kassirlar smenalari (World), aks holda haqiqiylari. */
    @Query("""
            select s from CashShift s where s.openedAt >= :from and s.openedAt < :to
               and s.cashierId in (select u.id from User u where u.demo = :demo)
             order by s.openedAt desc
            """)
    List<CashShift> findOpenedBetween(@Param("from") LocalDateTime from, @Param("to") LocalDateTime to,
                                      @Param("demo") boolean demo);
}
