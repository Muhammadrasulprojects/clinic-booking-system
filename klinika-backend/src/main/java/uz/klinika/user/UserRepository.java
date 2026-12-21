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

    /**
     * Shu telefon raqami boshqa bemor akkauntida bormi (16.13). Eski yozuvlar turli ko'rinishda bo'lishi mumkin,
     * shuning uchun faqat raqamlar solishtiriladi: "998901234567" yoki +998 siz "901234567". Demo va haqiqiy
     * dunyo alohida: demo registrator haqiqiy bemorning raqamini "band qila" olmaydi.
     */
    @Query(value = """
            SELECT EXISTS (SELECT 1 FROM users
                           WHERE role = 'PATIENT' AND demo = :demo AND id <> :exceptId
                             AND regexp_replace(COALESCE(phone, ''), '[^0-9]', '', 'g') IN (:digits, :shortDigits))
            """, nativeQuery = true)
    boolean patientPhoneTaken(@Param("digits") String digits, @Param("shortDigits") String shortDigits,
                              @Param("demo") boolean demo, @Param("exceptId") long exceptId);

    Optional<User> findByTelegramLinkCode(String code);

    Optional<User> findByTelegramChatId(Long chatId);

    /** Har bir so'rovda chaqiriladi: bir nechta kichik ustun, primary key bo'yicha. */
    @Query("""
            select new uz.klinika.security.AuthState(u.enabled, u.role, u.permissions, u.tokensValidAfter, u.demo)
            from User u where u.id = :id
            """)
    Optional<AuthState> findAuthState(@Param("id") Long id);

    Optional<User> findByCalendarToken(String calendarToken);

    @Query("select u.demo from User u where u.id = :id")
    Optional<Boolean> findDemoById(@Param("id") Long id);

    /** Registratura qidiruvi: faqat shu dunyodagi (haqiqiy yoki demo) bemorlar. */
    @Query("""
            select u from User u
            where u.role = :role and u.demo = :demo
              and (:pattern = '' or lower(u.fullName) like :pattern or lower(u.email) like :pattern
                   or u.phone like :pattern)
            """)
    Page<User> searchInWorld(@Param("role") Role role, @Param("demo") boolean demo, @Param("pattern") String pattern,
                             Pageable pageable);

    /** pattern: "%matn%" kichik harflarda, yoki bo'sh qator (filtrsiz). */
    @Query("""
            select u from User u
            where u.role = :role
              and (:pattern = '' or lower(u.fullName) like :pattern or lower(u.email) like :pattern
                   or u.phone like :pattern)
            """)
    Page<User> search(@Param("role") Role role, @Param("pattern") String pattern, Pageable pageable);

    /** Telegram'ni ulagan shu roldagi foydalanuvchilar (xodimlarga xabar, 16.6). */
    java.util.List<User> findByRoleAndTelegramChatIdIsNotNull(Role role);
}
