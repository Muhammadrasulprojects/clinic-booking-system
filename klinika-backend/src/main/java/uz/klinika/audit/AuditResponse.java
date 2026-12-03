package uz.klinika.audit;

import uz.klinika.common.I18n;

import java.time.LocalDateTime;

/** actorFullName: xodimning ismi (email o'rniga ko'rsatish uchun); tizim yoki noma'lum bo'lsa null. */
public record AuditResponse(
        Long id,
        Long actorId,
        String actorName,
        String actorFullName,
        String actorRole,
        AuditAction action,
        AuditAction.Category category,
        String entityType,
        Long entityId,
        String details,
        String ip,
        LocalDateTime createdAt
) {
    public static AuditResponse from(AuditEntry e, String actorFullName) {
        return new AuditResponse(e.getId(), e.getActorId(), e.getActorName(), actorFullName, e.getActorRole(),
                e.getAction(), e.getAction().category(), e.getEntityType(), e.getEntityId(), AuditText.translate(e.getDetails(), I18n.lang()), e.getIp(),
                e.getCreatedAt());
    }
}
