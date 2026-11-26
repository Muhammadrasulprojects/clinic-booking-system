package uz.klinika.catalog;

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
import uz.klinika.doctor.Doctor;

import java.math.BigDecimal;

/** Shifokor ko'rsatadigan xizmat: konsultatsiya, EKG, UZI va hokazo. */
@Entity
@Table(name = "services")
@Getter
@Setter
@NoArgsConstructor
public class MedicalService {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "doctor_id", nullable = false)
    private Doctor doctor;

    @Column(nullable = false)
    private String name;

    @Column(name = "duration_minutes", nullable = false)
    private int durationMinutes;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal price;

    @Column(nullable = false)
    private boolean active = true;

    /**
     * Katalogdagi xizmat. Bazadagi trigger nomi bo'yicha o'zi bog'laydi (V17), shuning uchun bu yerda faqat o'qiladi.
     * Yangi saqlangan obyektda flush/refresh'gacha null bo'lishi mumkin.
     */
    @Column(name = "catalog_id", insertable = false, updatable = false)
    private Long catalogId;

    /** Shu xizmatdan shifokor ulushi (%). Bo'sh bo'lsa, shifokorning umumiy foizi qo'llanadi. Faqat admin belgilaydi. */
    @Column(name = "commission_percent", precision = 5, scale = 2)
    private BigDecimal commissionPercent;

    public MedicalService(Doctor doctor, String name, int durationMinutes, BigDecimal price) {
        this.doctor = doctor;
        this.name = name;
        this.durationMinutes = durationMinutes;
        this.price = price;
    }
}
