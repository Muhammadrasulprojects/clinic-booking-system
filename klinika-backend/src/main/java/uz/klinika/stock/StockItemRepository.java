package uz.klinika.stock;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface StockItemRepository extends JpaRepository<StockItem, Long> {

    @Query("select i from StockItem i where lower(i.name) = lower(:name)")
    Optional<StockItem> findByExactName(@Param("name") String name);

    /** Bir mahsulotga bir vaqtda berish (dispense) ketma-ket bajarilsin: qoldiq manfiy bo'lib ketmasin. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select i from StockItem i where i.id = :id")
    Optional<StockItem> lockById(@Param("id") Long id);
}
