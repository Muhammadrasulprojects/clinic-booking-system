package uz.klinika.errorlog;

import java.time.LocalDateTime;

public record ErrorEventResponse(
        Long id,
        String source,            // CLIENT (brauzer) yoki SERVER
        String message,
        String detail,            // stack, qisqartirilgan
        String path,
        String userAgent,
        String appVersion,
        int occurrences,
        LocalDateTime firstSeen,
        LocalDateTime lastSeen,
        boolean resolved,
        String userName
) {
}
