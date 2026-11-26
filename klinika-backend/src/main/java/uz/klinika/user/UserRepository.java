package uz.klinika.user;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import uz.klinika.security.AuthState;

import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Long> {

    Optional<User> findByEmail(String email);

    boolean existsByEmail(String email);

    Optional<User> findByTelegramLinkCode(String code);

    Optional<User> findByTelegramChatId(Long chatId);

    /** Har bir so'rovda chaqiriladi: bir nechta kichik ustun, primary key bo'yicha. */
    @Query("""
            select new uz.klinika.security.AuthState(u.enabled, u.role, u.permissions, u.tokensValidAfter)
            from User u where u.id = :id
            """)
    Optional<AuthState> findAuthState(@Param("id") Long id);

    Optional<User> findByCalendarToken(String calendarToken);

    /** pattern: "%matn%" kichik harflarda, yoki bo'sh qator (filtrsiz). */
    @Query("""
            select u from User u
            where u.role = :role
              and (:pattern = '' or lower(u.fullName) like :pattern or lower(u.email) like :pattern
                   or u.phone like :pattern)
            """)
    Page<User> search(@Param("role") Role role, @Param("pattern") String pattern, Pageable pageable);
}
