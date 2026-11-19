package uz.klinika.template;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

/** Shifokorning shaxsiy shabloni: tez-tez uchraydigan tashxis va retsept to'plami. */
@Entity
@Table(name = "record_templates")
@Getter
@Setter
@NoArgsConstructor
public class RecordTemplate {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "doctor_id", nullable = false)
    private Long doctorId;

    @Column(nullable = false)
    private String name;

    private String complaints;

    private String diagnosis;

    @Column(name = "icd10_code")
    private String icd10Code;

    private String recommendations;

    @Column(name = "items_json", nullable = false)
    private String itemsJson = "[]";

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;
}
