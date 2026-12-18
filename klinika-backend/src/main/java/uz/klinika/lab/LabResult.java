package uz.klinika.lab;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityListeners;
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
import org.hibernate.annotations.SQLRestriction;
import uz.klinika.appointment.Appointment;
import uz.klinika.family.FamilyMember;
import uz.klinika.orders.ClinicalOrder;
import uz.klinika.user.User;
import uz.klinika.live.LiveEntityListener;

import java.time.LocalDateTime;

/**
 * Tahlil natijasi haqida ma'lumot. Faylning o'zi omborda (FileStorage), bu yerda uning kaliti.
 * 16.12: "o'chirilgan" natija bazada va omborda qoladi (deleted_at), barcha ro'yxatlardan esa yashiriladi;
 * admin uni "Tizim → O'chirilgan fayllar"da ko'radi va qaytaradi.
 */
@Entity
@SQLRestriction("deleted_at IS NULL")
@EntityListeners(LiveEntityListener.class)
@Table(name = "lab_results")
@Getter
@Setter
@NoArgsConstructor
public class LabResult {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "patient_id", nullable = false)
    private User patient;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "family_member_id")
    private FamilyMember familyMember;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "appointment_id", nullable = false)
    private Appointment appointment;

    /** Natija qaysi buyurtma uchun yuklangan (qo'lda yuklangan bo'lsa null). */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "order_id")
    private ClinicalOrder order;

    @Column(nullable = false)
    private String title;

    @Column(name = "file_name", nullable = false)
    private String fileName;

    @Column(name = "content_type", nullable = false)
    private String contentType;

    @Column(name = "size_bytes", nullable = false)
    private long sizeBytes;

    /** Ombordagi kalit. Foydalanuvchi bergan fayl nomi emas, tasodifiy UUID: nomlar to'qnashmaydi va taxmin qilib bo'lmaydi. */
    @Column(name = "storage_key", nullable = false)
    private String storageKey;

    @Column(name = "uploaded_by", nullable = false)
    private Long uploadedBy;

    @Column(name = "uploaded_by_name", nullable = false)
    private String uploadedByName;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "deleted_at")
    private LocalDateTime deletedAt;

    @Column(name = "deleted_by")
    private Long deletedBy;

    public String getPersonName() {
        return familyMember != null ? familyMember.getFullName() : patient.getFullName();
    }

    public Long getFamilyMemberId() {
        return familyMember != null ? familyMember.getId() : null;
    }
}
