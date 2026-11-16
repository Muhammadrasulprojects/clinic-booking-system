package uz.klinika.user;

import java.time.LocalDateTime;

public record AdminUserResponse(
        Long id, String email, String fullName, String phone, Role role, boolean enabled, LocalDateTime createdAt
) {
    public static AdminUserResponse from(User u) {
        return new AdminUserResponse(u.getId(), u.getEmail(), u.getFullName(), u.getPhone(), u.getRole(),
                u.isEnabled(), u.getCreatedAt());
    }
}
