package uz.klinika.labvalue;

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

/** Tahlilning bitta ko'rsatkichi (masalan, gemoglobin 135 g/l, norma 120–160). */
@Entity
@EntityListeners(LiveEntityListener.class)
@Table(name = "lab_values")
@Getter
@Setter
@NoArgsConstructor
public class LabValue {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "order_id", nullable = false)
    private Long orderId;

    @Column(name = "appointment_id", nullable = false)
    private Long appointmentId;

    @Column(name = "patient_id", nullable = false)
    private Long patientId;

    @Column(name = "family_member_id")
    private Long familyMemberId;

    @Column(nullable = false)
    private String name;

    @Column(precision = 14, scale = 4)
    private BigDecimal value;

    @Column(name = "text_value")
    private String textValue;

    private String unit;

    @Column(name = "ref_min", precision = 14, scale = 4)
    private BigDecimal refMin;

    @Column(name = "ref_max", precision = 14, scale = 4)
    private BigDecimal refMax;

    @Enumerated(EnumType.STRING)
    private LabFlag flag;

    @Column(name = "sort_order", nullable = false)
    private int sortOrder;

    @Column(name = "measured_at", nullable = false)
    private LocalDateTime measuredAt;
}
