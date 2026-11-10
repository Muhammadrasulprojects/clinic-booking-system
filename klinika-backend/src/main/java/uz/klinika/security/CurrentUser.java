package uz.klinika.security;

import uz.klinika.user.Role;

/**
 * Tokendan olingan joriy foydalanuvchi. Controllerlarda
 * {@code @AuthenticationPrincipal CurrentUser current} orqali olinadi.
 */
public record CurrentUser(Long id, String email, Role role) {
}
