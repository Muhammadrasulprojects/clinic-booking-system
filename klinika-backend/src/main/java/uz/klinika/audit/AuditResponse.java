package uz.klinika.audit;

import java.time.LocalDateTime;

public record AuditResponse(
        Long id,
        String actorName,
        String actorRole,
        AuditAction action,
        String entityType,
        Long entityId,
        String details,
        LocalDateTime createdAt
) {
    public static AuditResponse from(AuditEntry e) {
        return new AuditResponse(e.getId(), e.getActorName(), e.getActorRole(), e.getAction(),
                e.getEntityType(), e.getEntityId(), e.getDetails(), e.getCreatedAt());
    }
}
