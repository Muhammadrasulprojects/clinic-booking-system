package uz.klinika.security;

import uz.klinika.user.Role;

import java.time.LocalDateTime;

/**
 * Har bir so'rovda bazadan o'qiladigan kichik holat: akkaunt faolmi, roli, ruxsatlari, tokenlar qachondan yaroqli,
 * demo akkauntmi (demo foydalanuvchi faqat demo ma'lumotlarni ko'radi, World).
 */
public record AuthState(boolean enabled, Role role, String permissions, LocalDateTime tokensValidAfter, boolean demo) {
}
