package uz.klinika.record;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** XKT-10 (ICD-10) ma'lumotnomasi: tashxis kodi va nomi. Faqat o'qiladi, V6 va V26 migratsiyalarda to'ldirilgan. */
@Entity
@Table(name = "icd10_codes")
@Getter
@NoArgsConstructor
public class Icd10Code {

    @Id
    private String code;

    @Column(nullable = false)
    private String name;

    /** 16.11 (V26): ruscha va inglizcha nomlar. */
    @Column(name = "name_ru")
    private String nameRu;

    @Column(name = "name_en")
    private String nameEn;
}
