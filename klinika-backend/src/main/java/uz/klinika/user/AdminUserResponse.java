package uz.klinika.user;

import java.time.LocalDateTime;

/**
 * customPermissions: admin ruxsatlarni standartdan farqli belgilagan. demo: namunaviy akkaunt.
 * mustChangePassword: vaqtinchalik parol berilgan, foydalanuvchi hali o'z parolini qo'ymagan.
 */
public record AdminUserResponse(
        Long id, String email, String fullName, String phone, Role role, boolean enabled, LocalDateTime createdAt,
        boolean twoFactorEnabled, boolean customPermissions, boolean demo, boolean mustChangePassword
) {
    public static AdminUserResponse from(User u) {
        return new AdminUserResponse(u.getId(), u.getEmail(), u.getFullName(), u.getPhone(), u.getRole(),
                u.isEnabled(), u.getCreatedAt(), u.isTotpEnabled(), u.getPermissions() != null,
                u.isDemo(), u.isMustChangePassword());
    }
}
