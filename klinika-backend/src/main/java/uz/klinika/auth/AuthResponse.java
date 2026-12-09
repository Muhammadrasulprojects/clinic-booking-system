package uz.klinika.auth;

import uz.klinika.user.UserResponse;

/**
 * token: qisqa muddatli access token (refresh token esa HttpOnly cookie'da keladi, JSON'da emas).
 * twoFactorRequired: parol to'g'ri, endi ilova kodi kerak; challenge shu bosqich uchun 5 daqiqalik token.
 * verifyEmail: ro'yxatdan o'tildi, endi shu emailga kelgan kodni kiritish kerak (seans hali yo'q).
 */
public record AuthResponse(String token, UserResponse user, boolean twoFactorRequired, String challenge, String verifyEmail) {

    public AuthResponse(String token, UserResponse user) {
        this(token, user, false, null, null);
    }

    public static AuthResponse twoFactor(String challenge) {
        return new AuthResponse(null, null, true, challenge, null);
    }

    public static AuthResponse verifyEmail(String email) {
        return new AuthResponse(null, null, false, null, email);
    }
}
