package uz.klinika.stock;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;

public interface StockMovementRepository extends JpaRepository<StockMovement, Long> {

    @Query("select m from StockMovement m join fetch m.item order by m.createdAt desc, m.id desc")
    List<StockMovement> findRecent(Pageable pageable);

    /** Qabullar bo'yicha ombordan berilgan miqdor (musbat). [appointmentId, itemId, miqdor] */
    @Query("""
            select m.appointmentId, m.item.id, sum(-m.quantity) from StockMovement m
             where m.appointmentId in :appointmentIds and m.type = uz.klinika.stock.MovementType.DISPENSE
             group by m.appointmentId, m.item.id
            """)
    List<Object[]> dispensedFor(@Param("appointmentIds") Collection<Long> appointmentIds);

    /** Berilgan sanadan beri sarf (musbat), mahsulot kesimida. [itemId, miqdor] */
    @Query("""
            select m.item.id, sum(-m.quantity) from StockMovement m
             where m.type = uz.klinika.stock.MovementType.DISPENSE and m.createdAt >= :since
             group by m.item.id
            """)
    List<Object[]> consumptionSince(@Param("since") LocalDateTime since);

    @Query("select m from StockMovement m join fetch m.item where m.item.id = :itemId order by m.createdAt desc, m.id desc")
    List<StockMovement> findByItem(@Param("itemId") Long itemId, Pageable pageable);
}
