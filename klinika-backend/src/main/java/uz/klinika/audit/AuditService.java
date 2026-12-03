package uz.klinika.audit;

import uz.klinika.common.World;
import jakarta.persistence.criteria.Predicate;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import uz.klinika.common.PageRequests;
import uz.klinika.common.PageResponse;
import uz.klinika.security.CurrentUser;
import uz.klinika.user.User;
import uz.klinika.user.UserRepository;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * Audit jurnali: muhim amallarni "kim, qachon, qayerdan, nima" ko'rinishida saqlaydi.
 *
 * log(): yozuv asosiy amal bilan bitta tranzaksiyada saqlanadi: amal bekor bo'lsa, jurnalda ham qolmaydi.
 * record(): xavfsizlik hodisalari uchun alohida tranzaksiya. Masalan, noto'g'ri parol: amal xato bilan
 * tugaydi (rollback), lekin urinish jurnalda qolishi kerak.
 *
 * Tibbiy ma'lumotning o'zi (tashxis, dori) jurnalga yozilmaydi, faqat qaysi yozuvga tegilgani.
 */
@Service
@RequiredArgsConstructor
public class AuditService {

    private static final int MAX_DETAILS = 500;
    public static final int EXPORT_LIMIT = 10_000;

    private final AuditRepository auditRepository;
    private final World world;
    private final UserRepository userRepository;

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
        save(actorId, actorName, actorRole, action, entityType, entityId, details);
    }

    /** Kim qilgani aniq ko'rsatiladi (kirish paytida SecurityContext hali bo'sh). Alohida tranzaksiyada. */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void record(User actor, AuditAction action, String details) {
        save(actor.getId(), actor.getEmail(), actor.getRole().name(), action, "user", actor.getId(), details);
    }

    /** Kirmagan foydalanuvchining amali (masalan, ro'yxatdan o'tish): kim — "guest". */
    @Transactional
    public void logGuest(AuditAction action, String entityType, Long entityId, String details) {
        save(null, GUEST, null, action, entityType, entityId, details);
    }

    public static final String GUEST = "guest";

    /** Akkaunt topilmagan urinishlar (masalan, mavjud bo'lmagan email bilan kirish). */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void recordAnonymous(String actorName, AuditAction action, String details) {
        save(null, actorName == null || actorName.isBlank() ? "?" : cut(actorName, 255), null, action, null, null, details);
    }

    /** So'rov davomida jurnalga yozilganini belgilaydi: ApiAuditInterceptor shu so'rovni qayta yozmaydi. */
    public static final String LOGGED_ATTRIBUTE = AuditService.class.getName() + ".logged";

    private void save(Long actorId, String actorName, String actorRole, AuditAction action, String entityType,
                      Long entityId, String details) {
        if (RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attrs) {
            attrs.getRequest().setAttribute(LOGGED_ATTRIBUTE, Boolean.TRUE);
        }
        auditRepository.save(new AuditEntry(actorId, actorName, actorRole, action, entityType, entityId,
                details == null ? null : cut(details, MAX_DETAILS), clientIp()));
    }

    @Transactional(readOnly = true)
    public PageResponse<AuditResponse> search(AuditAction action, int page, int size) {
        return search(new AuditFilter(action, null, null, null, null, null, null, null, null), page, size);
    }

    @Transactional(readOnly = true)
    public PageResponse<AuditResponse> search(AuditFilter filter, int page, int size) {
        world.enterReports();
        var pageable = PageRequests.of(page, size, Sort.by(Sort.Direction.DESC, "id"));
        Page<AuditEntry> result = auditRepository.findAll(spec(filter), pageable);
        Map<Long, String> names = names(result.getContent());
        return PageResponse.from(result.map(e -> AuditResponse.from(e, names.get(e.getActorId()))));
    }

    /** Eksport uchun: oxirgi EXPORT_LIMIT ta yozuv. */
    @Transactional(readOnly = true)
    public List<AuditResponse> export(AuditFilter filter) {
        world.enterReports();
        var pageable = PageRequests.of(0, 100, Sort.by(Sort.Direction.DESC, "id"));
        List<AuditEntry> all = new ArrayList<>();
        Page<AuditEntry> chunk = auditRepository.findAll(spec(filter), pageable);
        all.addAll(chunk.getContent());
        while (chunk.hasNext() && all.size() < EXPORT_LIMIT) {
            chunk = auditRepository.findAll(spec(filter), chunk.nextPageable());
            all.addAll(chunk.getContent());
        }
        Map<Long, String> names = names(all);
        return all.stream().map(e -> AuditResponse.from(e, names.get(e.getActorId()))).toList();
    }

    private Map<Long, String> names(List<AuditEntry> entries) {
        List<Long> ids = entries.stream().map(AuditEntry::getActorId).filter(Objects::nonNull).distinct().toList();
        if (ids.isEmpty()) return Map.of();
        return userRepository.findAllById(ids).stream()
                .collect(Collectors.toMap(User::getId, User::getFullName, (a, b) -> a));
    }

    static Specification<AuditEntry> spec(AuditFilter f) {
        return (root, query, cb) -> {
            List<Predicate> where = new ArrayList<>();
            if (f.action() != null) {
                where.add(cb.equal(root.get("action"), f.action()));
            } else if (f.category() != null) {
                List<AuditAction> inCategory = Arrays.stream(AuditAction.values())
                        .filter(a -> a.category() == f.category()).toList();
                where.add(root.get("action").in(inCategory));
            }
            if (f.actorId() != null) where.add(cb.equal(root.get("actorId"), f.actorId()));
            if (f.actor() != null && !f.actor().isBlank()) {
                String text = f.actor().trim().toLowerCase(Locale.ROOT);
                // Ism bo'yicha ham qidirish: mos foydalanuvchilar id'lari subquery orqali
                var sub = query.subquery(Long.class);
                var u = sub.from(User.class);
                sub.select(u.get("id")).where(cb.like(cb.lower(u.get("fullName")), "%" + escape(text) + "%", '\\'));
                where.add(cb.or(
                        cb.like(cb.lower(root.get("actorName")), "%" + escape(text) + "%", '\\'),
                        root.get("actorId").in(sub)));
            }
            if (f.role() != null && !f.role().isBlank()) {
                if ("SYSTEM".equals(f.role())) where.add(cb.isNull(root.get("actorRole")));
                else where.add(cb.equal(root.get("actorRole"), f.role()));
            }
            if (f.entityType() != null && !f.entityType().isBlank()) where.add(cb.equal(root.get("entityType"), f.entityType()));
            if (f.entityId() != null) where.add(cb.equal(root.get("entityId"), f.entityId()));
            if (f.from() != null) where.add(cb.greaterThanOrEqualTo(root.get("createdAt"), f.from().atStartOfDay()));
            if (f.to() != null) where.add(cb.lessThan(root.get("createdAt"), f.to().plusDays(1).atStartOfDay()));
            return cb.and(where.toArray(Predicate[]::new));
        };
    }

    private static String escape(String text) {
        return text.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }

    private static String cut(String s, int max) {
        return s.length() > max ? s.substring(0, max) : s;
    }

    /** Joriy so'rovning IP manzili (proksi ortida ham: server.forward-headers-strategy=native). */
    private static String clientIp() {
        if (RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attrs) {
            HttpServletRequest request = attrs.getRequest();
            return cut(request.getRemoteAddr(), 64);
        }
        return null;
    }
}
