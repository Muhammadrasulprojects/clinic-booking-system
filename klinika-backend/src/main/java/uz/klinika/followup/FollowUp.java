package uz.klinika.followup;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;
import uz.klinika.appointment.Appointment;
import uz.klinika.doctor.Doctor;
import uz.klinika.family.FamilyMember;
import uz.klinika.user.User;

import java.time.LocalDate;
import java.time.LocalDateTime;

/** Shifokor belgilagan qayta qabul sanasi. Bir qabulga bitta. */
@Entity
@Table(name = "follow_ups")
@Getter
@Setter
@NoArgsConstructor
public class FollowUp {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "appointment_id", nullable = false, unique = true)
    private Appointment appointment;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "patient_id", nullable = false)
    private User patient;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "family_member_id")
    private FamilyMember familyMember;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "doctor_id", nullable = false)
    private Doctor doctor;

    @Column(name = "due_date", nullable = false)
    private LocalDate dueDate;

    private String note;

    /** Eslatma yuborilgan vaqt (null = hali yuborilmagan). */
    @Column(name = "reminded_at")
    private LocalDateTime remindedAt;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    public String personName() {
        return familyMember != null ? familyMember.getFullName() : patient.getFullName();
    }

    public long memberKey() {
        return familyMember != null ? familyMember.getId() : 0L;
    }
}
