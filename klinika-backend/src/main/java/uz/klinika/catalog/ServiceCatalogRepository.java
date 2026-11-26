package uz.klinika.catalog;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface ServiceCatalogRepository extends JpaRepository<ServiceCatalog, Long> {

    @Query("select c from ServiceCatalog c where lower(c.name) = lower(:name)")
    Optional<ServiceCatalog> findByNameIgnoreCase(@Param("name") String name);

    List<ServiceCatalog> findAllByOrderByNameAsc();
}
