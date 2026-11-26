package uz.klinika.record;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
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

import java.math.BigDecimal;

@Entity
@Table(name = "prescription_items")
@Getter
@Setter
@NoArgsConstructor
public class PrescriptionItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "record_id", nullable = false)
    private MedicalRecord record;

    @Column(name = "sort_order", nullable = false)
    private int sortOrder;

    @Column(name = "drug_name", nullable = false)
    private String drugName;

    private String dosage;

    private String frequency;

    private String duration;

    private String note;

    @Column(name = "times_per_day")
    private Integer timesPerDay;

    private Integer days;

    /** Ombor mahsuloti (ixtiyoriy): bog'langan bo'lsa, klinika shu dorini bemorga beradi. */
    @Column(name = "stock_item_id")
    private Long stockItemId;

    @Column(name = "quantity")
    private BigDecimal quantity;
}
