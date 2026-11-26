package uz.klinika.stock;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import uz.klinika.live.LiveEntityListener;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@EntityListeners(LiveEntityListener.class)
@Table(name = "stock_batches")
@Getter
@Setter
@NoArgsConstructor
public class StockBatch {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "item_id", nullable = false)
    private StockItem item;

    @Column(name = "batch_no")
    private String batchNo;

    @Column(name = "expires_on")
    private LocalDate expiresOn;

    @Column(name = "quantity_in", nullable = false, precision = 12, scale = 2)
    private BigDecimal quantityIn;

    @Column(name = "quantity_left", nullable = false, precision = 12, scale = 2)
    private BigDecimal quantityLeft;

    private String supplier;

    /** Kirim narxi, 1 o'lchov birligi uchun (so'm): ombordagi tovar qiymatini hisoblash uchun. */
    @Column(name = "unit_cost", precision = 12, scale = 2)
    private BigDecimal unitCost;

    @Column(name = "received_at", nullable = false)
    private LocalDateTime receivedAt;

    @Column(name = "received_by", nullable = false)
    private Long receivedBy;

    public boolean isExpired(LocalDate today) {
        return expiresOn != null && expiresOn.isBefore(today);
    }
}
