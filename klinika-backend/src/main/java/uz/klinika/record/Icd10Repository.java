package uz.klinika.record;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface Icd10Repository extends JpaRepository<Icd10Code, String> {

    /** pattern: "%matn%" kichik harflarda. Kod yoki nom bo'yicha qidiradi. */
    @Query("""
            select c from Icd10Code c
            where lower(c.code) like :pattern or lower(c.name) like :pattern
            order by c.code
            """)
    List<Icd10Code> search(@Param("pattern") String pattern, Pageable pageable);
}
