package uz.klinika.record;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OneToOne;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.BatchSize;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;
import uz.klinika.appointment.Appointment;
import uz.klinika.doctor.Doctor;
import uz.klinika.user.User;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/** Bitta tashrif bo'yicha tibbiy yozuv: shikoyat, tashxis, tavsiya va retsept. */
@Entity
@Table(name = "medical_records")
@Getter
@Setter
@NoArgsConstructor
public class MedicalRecord {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "appointment_id", nullable = false, unique = true)
    private Appointment appointment;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "doctor_id", nullable = false)
    private Doctor doctor;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "patient_id", nullable = false)
    private User patient;

    private String complaints;

    private String diagnosis;

    @Column(name = "icd10_code")
    private String icd10Code;

    private String recommendations;

    /** Retsept qatorlari. Yozuv saqlanganda birga saqlanadi, ro'yxatdan olib tashlangani bazadan ham o'chadi. */
    @OneToMany(mappedBy = "record", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("sortOrder")
    @BatchSize(size = 50) // bir nechta yozuv ro'yxatida dorilar bitta so'rovda yuklanadi
    private List<PrescriptionItem> items = new ArrayList<>();

    /** Yopilgandan keyingi tuzatishlar tarixi. Faqat qo'shiladi. */
    @OneToMany(mappedBy = "record", cascade = CascadeType.ALL)
    @OrderBy("id")
    @BatchSize(size = 50)
    private List<RecordRevision> revisions = new ArrayList<>();

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    public MedicalRecord(Appointment appointment) {
        this.appointment = appointment;
        this.doctor = appointment.getDoctor();
        this.patient = appointment.getPatient();
    }
}
