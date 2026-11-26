package uz.klinika.security;

import uz.klinika.user.Role;

import java.time.LocalDateTime;

/** Har bir so'rovda bazadan o'qiladigan kichik holat: akkaunt faolmi, roli, ruxsatlari, tokenlar qachondan yaroqli. */
public record AuthState(boolean enabled, Role role, String permissions, LocalDateTime tokensValidAfter) {
}
