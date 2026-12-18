package uz.klinika.orders;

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
import org.hibernate.annotations.CreationTimestamp;
import uz.klinika.appointment.Appointment;
import uz.klinika.doctor.Doctor;
import uz.klinika.family.FamilyMember;
import uz.klinika.specialty.Specialty;
import uz.klinika.user.User;
import uz.klinika.live.LiveEntityListener;

import java.time.LocalDateTime;

/** Shifokorning tahlil buyurtmasi yoki boshqa mutaxassisga yo'llanmasi. */
@Entity
@EntityListeners(LiveEntityListener.class)
@Table(name = "clinical_orders")
@Getter
@Setter
@NoArgsConstructor
public class ClinicalOrder {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private OrderKind kind;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "appointment_id", nullable = false)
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

    @Column(nullable = false)
    private String title;

    private String note;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "target_specialty_id")
    private Specialty targetSpecialty;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private OrderStatus status = OrderStatus.ORDERED;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "done_at")
    private LocalDateTime doneAt;

    /** Buyurtmani bajargan laborantning foydalanuvchi id'si. */
    @Column(name = "handled_by")
    private Long handledBy;

    /** 16.11 (V26): kim (laborant yoki shifokor), qachon va nima uchun bekor qildi. */
    @Column(name = "cancel_reason", length = 300)
    private String cancelReason;

    @Column(name = "cancelled_at")
    private LocalDateTime cancelledAt;

    @Column(name = "cancelled_by")
    private Long cancelledBy;

    public String personName() {
        return familyMember != null ? familyMember.getFullName() : patient.getFullName();
    }
}
