package uz.klinika.record;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** XKT-10 (ICD-10) ma'lumotnomasi: tashxis kodi va nomi. Faqat o'qiladi, V6 migratsiyada to'ldirilgan. */
@Entity
@Table(name = "icd10_codes")
@Getter
@NoArgsConstructor
public class Icd10Code {

    @Id
    private String code;

    @Column(nullable = false)
    private String name;
}
