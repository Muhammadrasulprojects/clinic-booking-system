package uz.klinika.health;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface HealthProfileRepository extends JpaRepository<HealthProfile, Long> {

    @Query("""
            select h from HealthProfile h where h.ownerId = :ownerId
               and ((:memberId is null and h.familyMemberId is null) or h.familyMemberId = :memberId)
            """)
    Optional<HealthProfile> findPerson(@Param("ownerId") Long ownerId, @Param("memberId") Long memberId);
}
