package uz.klinika.record;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface Icd10Repository extends JpaRepository<Icd10Code, String> {

    /**
     * pattern: "%matn%" kichik harflarda; code: nuqtasiz kod boshi ("j069%"). Kod yoki uch tildagi nom bo'yicha
     * qidiradi; kodi mos kelganlar birinchi.
     */
    @Query("""
            select c from Icd10Code c
            where replace(lower(c.code), '.', '') like :code or lower(c.name) like :pattern
               or lower(coalesce(c.nameRu, '')) like :pattern or lower(coalesce(c.nameEn, '')) like :pattern
            order by case when replace(lower(c.code), '.', '') like :code then 0 else 1 end, c.code
            """)
    List<Icd10Code> search(@Param("pattern") String pattern, @Param("code") String code, Pageable pageable);
}
