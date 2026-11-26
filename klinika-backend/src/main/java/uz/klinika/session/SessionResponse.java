package uz.klinika.session;

import java.time.LocalDateTime;

/** device: "Chrome · Windows" yoki null (frontend "Noma'lum qurilma" deb ko'rsatadi). current: shu brauzer. */
public record SessionResponse(Long id, String device, String ip, LocalDateTime createdAt, LocalDateTime lastUsedAt,
                              LocalDateTime expiresAt, boolean current) {

    static SessionResponse from(UserSession s, boolean current) {
        return new SessionResponse(s.getId(), ClientInfo.describe(s.getUserAgent()), s.getIp(), s.getCreatedAt(),
                s.getLastUsedAt(), s.getExpiresAt(), current);
    }
}
