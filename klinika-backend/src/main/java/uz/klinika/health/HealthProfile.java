package uz.klinika.health;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/** Bemorning (yoki oila a'zosining) doimiy sog'liq ma'lumotlari. Shifokor qabulda ko'radi, bemor o'zi to'ldiradi. */
@Entity
@Table(name = "health_profiles")
@Getter
@Setter
@NoArgsConstructor
public class HealthProfile {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "owner_id", nullable = false)
    private Long ownerId;

    @Column(name = "family_member_id")
    private Long familyMemberId;

    @Column(name = "birth_date")
    private LocalDate birthDate;

    private String gender;

    @Column(name = "blood_group")
    private String bloodGroup;

    private String rh;

    @Column(name = "height_cm")
    private Integer heightCm;

    @Column(name = "weight_kg", precision = 5, scale = 1)
    private BigDecimal weightKg;

    private String allergies;

    @Column(name = "chronic_conditions")
    private String chronicConditions;

    @Column(name = "current_medications")
    private String currentMedications;

    private String notes;

    @Column(name = "updated_by")
    private Long updatedBy;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;
}
