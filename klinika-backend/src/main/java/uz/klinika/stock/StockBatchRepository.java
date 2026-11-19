package uz.klinika.stock;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface StockBatchRepository extends JpaRepository<StockBatch, Long> {

    /** Ishlatsa bo'ladigan partiyalar: avval muddati yaqini (FEFO), muddatsizlari oxirida. */
    @Query("""
            select b from StockBatch b
            where b.item.id = :itemId and b.quantityLeft > 0
              and (b.expiresOn is null or b.expiresOn >= :today)
            order by case when b.expiresOn is null then 1 else 0 end, b.expiresOn, b.id
            """)
    List<StockBatch> findUsable(@Param("itemId") Long itemId, @Param("today") LocalDate today);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select b from StockBatch b join fetch b.item where b.id = :id")
    Optional<StockBatch> lockById(@Param("id") Long id);

    @Query("select b from StockBatch b join fetch b.item where b.quantityLeft > 0")
    List<StockBatch> findAllInStock();

    @Query("select b from StockBatch b join fetch b.item where b.item.id = :itemId order by b.receivedAt desc, b.id desc")
    List<StockBatch> findByItem(@Param("itemId") Long itemId);

    /** Muddati o'tib ketgan, lekin hali qoldig'i bor partiyalar. */
    @Query("select b from StockBatch b join fetch b.item where b.quantityLeft > 0 and b.expiresOn < :today")
    List<StockBatch> findExpiredInStock(@Param("today") LocalDate today);
}
