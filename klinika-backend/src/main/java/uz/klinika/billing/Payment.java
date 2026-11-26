package uz.klinika.billing;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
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
import java.time.LocalDateTime;

/** Bitta to'lov. O'zgartirilmaydi va o'chirilmaydi: kassa hisoboti shunga tayanadi. */
@Entity
@EntityListeners(LiveEntityListener.class)
@Table(name = "payments")
@Getter
@Setter
@NoArgsConstructor
public class Payment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "invoice_id", nullable = false)
    private Invoice invoice;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal amount;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private PaymentMethod method;

    @Column(name = "paid_at", nullable = false)
    private LocalDateTime paidAt;

    @Column(name = "received_by", nullable = false)
    private Long receivedBy;

    @Column(name = "received_by_name", nullable = false)
    private String receivedByName;

    /** Qaytarishda sabab (to'lovda bo'sh). */
    private String note;

    /** To'lov qabul qilingan kassa smenasi. */
    @Column(name = "shift_id")
    private Long shiftId;

    public boolean isRefund() {
        return amount.signum() < 0;
    }
}
