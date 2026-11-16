package uz.klinika.appointment;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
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
import uz.klinika.catalog.MedicalService;
import uz.klinika.doctor.Doctor;
import uz.klinika.user.User;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "appointments")
@Getter
@Setter
@NoArgsConstructor
public class Appointment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "patient_id", nullable = false)
    private User patient;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "doctor_id", nullable = false)
    private Doctor doctor;

    @Column(name = "start_at", nullable = false)
    private LocalDateTime startAt;

    @Column(name = "end_at", nullable = false)
    private LocalDateTime endAt;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private AppointmentStatus status;

    /** Shifokorning izohi yoki tashxisi (qabul o'tkazilgandan keyin yoziladi). */
    @Column(name = "doctor_note")
    private String doctorNote;

    /** Eslatma xati yuborilgan vaqt (null = hali yuborilmagan). */
    @Column(name = "reminder_sent_at")
    private LocalDateTime reminderSentAt;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "service_id")
    private MedicalService service;

    /** Yozilgan paytdagi xizmat nomi va narxi: keyin narx o'zgarsa ham bu qabul o'zgarmaydi. */
    @Column(name = "service_name")
    private String serviceName;

    @Column(precision = 12, scale = 2)
    private BigDecimal price;

    /** Qabulni registrator yozgan bo'lsa, uning foydalanuvchi id'si. */
    @Column(name = "booked_by")
    private Long bookedBy;

    /** Bemor klinikaga kelib, navbatga qo'shilgan vaqt. */
    @Column(name = "checked_in_at")
    private LocalDateTime checkedInAt;

    @Column(name = "queue_number")
    private Integer queueNumber;

    /** Shifokor bemorni xonaga chaqirgan vaqt. */
    @Column(name = "called_at")
    private LocalDateTime calledAt;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    public Appointment(User patient, Doctor doctor, LocalDateTime startAt, LocalDateTime endAt) {
        this.patient = patient;
        this.doctor = doctor;
        this.startAt = startAt;
        this.endAt = endAt;
        this.status = AppointmentStatus.PENDING;
    }
}
