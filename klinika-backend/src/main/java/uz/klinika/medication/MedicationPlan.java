package uz.klinika.medication;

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
import uz.klinika.family.FamilyMember;
import uz.klinika.user.User;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.Arrays;
import java.util.List;

/** Retseptdagi bitta dori uchun ichish jadvali. Shifokor "kuniga 3 mahal, 7 kun" yozganda o'zi yaratiladi. */
@Entity
@Table(name = "medication_plans")
@Getter
@Setter
@NoArgsConstructor
public class MedicationPlan {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "record_id", nullable = false)
    private Long recordId;

    @Column(name = "appointment_id", nullable = false)
    private Long appointmentId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "patient_id", nullable = false)
    private User patient;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "family_member_id")
    private FamilyMember familyMember;

    @Column(name = "drug_name", nullable = false)
    private String drugName;

    private String dosage;

    /** "08:00,14:00,20:00" */
    @Column(nullable = false)
    private String times;

    @Column(name = "start_date", nullable = false)
    private LocalDate startDate;

    @Column(name = "end_date", nullable = false)
    private LocalDate endDate;

    @Column(nullable = false)
    private boolean enabled = true;

    @Column(name = "last_sent_at")
    private LocalDateTime lastSentAt;

    public List<LocalTime> timeList() {
        return Arrays.stream(times.split(",")).map(String::trim).map(LocalTime::parse).toList();
    }
}
