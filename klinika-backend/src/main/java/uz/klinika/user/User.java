package uz.klinika.user;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(name = "users")
@Getter
@Setter
@NoArgsConstructor
public class User {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String email;

    @Column(name = "password_hash", nullable = false)
    private String passwordHash;

    @Column(name = "full_name", nullable = false)
    private String fullName;

    private String phone;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Role role;

    @Column(nullable = false)
    private boolean enabled = true;

    /** Xabarnomalar tili: "uz", "ru" yoki "en". */
    @Column(nullable = false)
    private String lang = "uz";

    /** Telegram bot bilan bog'langan chat (null = bog'lanmagan). */
    @Column(name = "telegram_chat_id")
    private Long telegramChatId;

    /** Bir martalik bog'lash kodi: foydalanuvchi botga /start <kod> yuboradi. */
    @Column(name = "telegram_link_code")
    private String telegramLinkCode;

    @Column(name = "telegram_link_expires_at")
    private LocalDateTime telegramLinkExpiresAt;

    /** Admin belgilagan ruxsatlar (vergul bilan). null: rol bo'yicha standart. Qarang: Permission. */
    private String permissions;

    /** Shu vaqtdan oldin berilgan access tokenlar qabul qilinmaydi ("barcha qurilmalardan chiqish", parol almashishi). */
    @Column(name = "tokens_valid_after")
    private LocalDateTime tokensValidAfter;

    @Column(name = "password_changed_at")
    private LocalDateTime passwordChangedAt;

    /** Ikki bosqichli kirish (TOTP) kaliti, shifrlangan. */
    /** Namunaviy akkaunt: hamma kira oladi, shuning uchun parol, email, 2FA va Telegram o'zgartirilmaydi. */
    @Column(nullable = false)
    private boolean demo;

    /** Admin vaqtinchalik parol bergan: foydalanuvchi o'z parolini qo'ymaguncha boshqa sahifalar ochilmaydi. */
    @Column(name = "must_change_password", nullable = false)
    private boolean mustChangePassword;

    /** Email egasi tasdiqlaganmi (16.6). Saytda o'zi ro'yxatdan o'tgan bemor kodni kiritmaguncha false. */
    @Column(name = "email_verified", nullable = false)
    private boolean emailVerified = true;

    @Column(name = "totp_secret")
    private String totpSecret;

    @Column(name = "totp_enabled", nullable = false)
    private boolean totpEnabled;

    @Column(name = "totp_last_step")
    private Long totpLastStep;

    /** Zaxira kodlarning SHA-256 xeshlari, vergul bilan. Ishlatilgan kod ro'yxatdan o'chiriladi. */
    @Column(name = "recovery_codes")
    private String recoveryCodes;

    /** Telefon kalendariga obuna havolasi uchun maxfiy kalit (null: o'chirilgan). */
    @Column(name = "calendar_token")
    private String calendarToken;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    public User(String email, String passwordHash, String fullName, String phone, Role role) {
        this.email = email;
        this.passwordHash = passwordHash;
        this.fullName = fullName;
        this.phone = phone;
        this.role = role;
    }
}
