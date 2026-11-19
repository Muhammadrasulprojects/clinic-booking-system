package uz.klinika.audit;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import uz.klinika.common.PageRequests;
import uz.klinika.common.PageResponse;
import uz.klinika.security.CurrentUser;

/**
 * Audit jurnali: muhim amallarni "kim, qachon, nima" ko'rinishida saqlaydi.
 * Yozuv asosiy amal bilan bitta tranzaksiyada saqlanadi: amal bekor bo'lsa, jurnalda ham qolmaydi.
 * Tibbiy ma'lumotning o'zi (tashxis, dori) jurnalga yozilmaydi, faqat qaysi yozuvga tegilgani.
 */
@Service
@RequiredArgsConstructor
public class AuditService {

    private static final int MAX_DETAILS = 500;

    private final AuditRepository auditRepository;

    @Transactional
    public void log(AuditAction action, String entityType, Long entityId, String details) {
        Long actorId = null;
        String actorName = "system";
        String actorRole = null;
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof CurrentUser user) {
            actorId = user.id();
            actorName = user.email();
            actorRole = user.role().name();
        }
        String safeDetails = details != null && details.length() > MAX_DETAILS
                ? details.substring(0, MAX_DETAILS) : details;
        auditRepository.save(new AuditEntry(actorId, actorName, actorRole, action, entityType, entityId, safeDetails));
    }

    @Transactional(readOnly = true)
    public PageResponse<AuditResponse> search(AuditAction action, int page, int size) {
        var pageable = PageRequests.of(page, size, Sort.by(Sort.Direction.DESC, "id"));
        var result = action == null ? auditRepository.findAll(pageable) : auditRepository.findByAction(action, pageable);
        return PageResponse.from(result.map(AuditResponse::from));
    }
}
