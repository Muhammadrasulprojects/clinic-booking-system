package uz.klinika.billing;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import uz.klinika.live.LiveEntityListener;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** Kassir smenasi. To'lov faqat ochiq smena bo'lganda qabul qilinadi; yopilganda naqd pul sanab solishtiriladi. */
@Entity
@EntityListeners(LiveEntityListener.class)
@Table(name = "cash_shifts")
@Getter
@Setter
@NoArgsConstructor
public class CashShift {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "cashier_id", nullable = false)
    private Long cashierId;

    @Column(name = "cashier_name", nullable = false)
    private String cashierName;

    @Column(name = "opened_at", nullable = false)
    private LocalDateTime openedAt;

    @Column(name = "opening_cash", nullable = false, precision = 12, scale = 2)
    private BigDecimal openingCash = BigDecimal.ZERO;

    @Column(name = "closed_at")
    private LocalDateTime closedAt;

    /** Yopilish paytidagi hisob-kitob: boshlang'ich + naqd tushum (qaytarishlar ayirilgan). */
    @Column(name = "expected_cash", precision = 12, scale = 2)
    private BigDecimal expectedCash;

    @Column(name = "counted_cash", precision = 12, scale = 2)
    private BigDecimal countedCash;

    private String note;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private ShiftStatus status;
}
