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
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

/**
 * Yopilgan tibbiy kartaga kiritilgan tuzatish: kim, nima uchun va tuzatishdan OLDIN yozuv qanday edi.
 * Setter yo'q: tuzatish tarixi o'zgartirilmaydi.
 */
@Entity
@Table(name = "medical_record_revisions")
@Getter
@NoArgsConstructor
public class RecordRevision {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "record_id", nullable = false)
    private MedicalRecord record;

    @Column(name = "edited_by_name", nullable = false)
    private String editedByName;

    @Column(nullable = false)
    private String reason;

    /** Tuzatishdan oldingi holat, JSON matn. */
    @Column(nullable = false)
    private String snapshot;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    public RecordRevision(MedicalRecord record, String editedByName, String reason, String snapshot) {
        this.record = record;
        this.editedByName = editedByName;
        this.reason = reason;
        this.snapshot = snapshot;
    }
}
