package uz.klinika.audit;

import java.time.LocalDate;

/**
 * Jurnal qidiruvi. Hamma maydon ixtiyoriy.
 * actor: email yoki ism bo'lagi; entity: "invoice", "user"...; from/to: kunlar (ikkalasi ham kiradi).
 */
public record AuditFilter(AuditAction action, AuditAction.Category category, String actor, Long actorId,
                          String role, String entityType, Long entityId, LocalDate from, LocalDate to) {

    public static AuditFilter empty() {
        return new AuditFilter(null, null, null, null, null, null, null, null, null);
    }
}
