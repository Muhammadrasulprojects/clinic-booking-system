package uz.klinika.doctor;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityListeners;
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
import uz.klinika.room.Room;
import uz.klinika.specialty.Specialty;
import uz.klinika.user.User;
import uz.klinika.cache.PublicCacheListener;

import java.math.BigDecimal;

/**
 * Shifokor profili. Login ma'lumotlari (email, parol, ism) users jadvalida,
 * bu yerda faqat shifokorga xos ma'lumotlar.
 */
@Entity
@EntityListeners(PublicCacheListener.class)
@Table(name = "doctors")
@Getter
@Setter
@NoArgsConstructor
public class Doctor {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false, unique = true)
    private User user;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "specialty_id", nullable = false)
    private Specialty specialty;

    private String bio;

    @Column(name = "experience_years", nullable = false)
    private int experienceYears;

    /** Saytdagi rasm manzili: tashqi havola yoki yuklangan rasm (/api/doctors/{id}/photo?v=...). */
    @Column(name = "photo_url")
    private String photoUrl;

    /** 16.9: admin yuklagan rasm fayl omboridagi kaliti va turi (tashqi havola bo'lsa, null). */
    @Column(name = "photo_key")
    private String photoKey;

    @Column(name = "photo_type")
    private String photoType;

    @Column(name = "slot_minutes", nullable = false)
    private int slotMinutes = 30;

    /** Qabul xonasi. Navbat ekranida ko'rsatiladi. Bir xonada bir nechta shifokor navbat bilan ishlashi mumkin. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "room_id")
    private Room room;

    @Column(nullable = false)
    private boolean active = true;

    /** Ish haqi: shifokor qabul qilingan to'lovlardan oladigan foiz (0-100). */
    @Column(name = "commission_percent", nullable = false, precision = 5, scale = 2)
    private BigDecimal commissionPercent = BigDecimal.ZERO;
}
