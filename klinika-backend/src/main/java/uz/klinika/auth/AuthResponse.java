package uz.klinika.auth;

import uz.klinika.user.UserResponse;

/**
 * token: qisqa muddatli access token (refresh token esa HttpOnly cookie'da keladi, JSON'da emas).
 * twoFactorRequired: parol to'g'ri, endi ilova kodi kerak; challenge shu bosqich uchun 5 daqiqalik token.
 */
public record AuthResponse(String token, UserResponse user, boolean twoFactorRequired, String challenge) {

    public AuthResponse(String token, UserResponse user) {
        this(token, user, false, null);
    }

    public static AuthResponse twoFactor(String challenge) {
        return new AuthResponse(null, null, true, challenge);
    }
}
