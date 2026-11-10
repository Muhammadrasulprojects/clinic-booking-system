package uz.klinika.auth;

import uz.klinika.user.UserResponse;

public record AuthResponse(String token, UserResponse user) {
}
