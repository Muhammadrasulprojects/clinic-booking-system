package uz.klinika.user;

import java.util.List;

/**
 * permissions: haqiqiy ruxsatlar (admin uchun hammasi). Frontend menyu va tugmalarni shunga qarab ko'rsatadi;
 * asl tekshiruv baribir backendda (SecurityConfig).
 */
public record UserResponse(Long id, String email, String fullName, String phone, Role role, String lang,
                           boolean telegramLinked, List<Permission> permissions, boolean twoFactorEnabled,
                           boolean demo, boolean mustChangePassword) {

    public static UserResponse from(User u) {
        return new UserResponse(u.getId(), u.getEmail(), u.getFullName(), u.getPhone(), u.getRole(), u.getLang(),
                u.getTelegramChatId() != null,
                Permission.effective(u.getRole(), u.getPermissions()).stream().sorted().toList(),
                u.isTotpEnabled(), u.isDemo(), u.isMustChangePassword());
    }
}
