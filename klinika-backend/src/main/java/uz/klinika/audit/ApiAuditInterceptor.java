package uz.klinika.audit;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.HandlerMapping;
import uz.klinika.security.CurrentUser;

import java.util.Map;
import java.util.Set;

/**
 * Jurnalda hamma amal ko'rinsin: alohida yozuvi bo'lmagan har bir muvaffaqiyatli o'zgartirish so'rovi
 * (POST, PUT, PATCH, DELETE) ham yoziladi. Yoziladigani: kim, qachon, IP, so'rov yo'li va obyekt raqami.
 * So'rov tanasi (tashxis, parol, xabar matni) yozilmaydi.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ApiAuditInterceptor implements HandlerInterceptor {

    private static final Set<String> CHANGES = Set.of("POST", "PUT", "PATCH", "DELETE");
    /** Amal emas: har sahifa ochilganda token yangilanadi. */
    // Brauzer xatolari o'z jurnaliga yoziladi (errorlog): audit jurnalini to'ldirmasin
    // Sayt tashriflari hisoblagichi (16.12) — har sahifa ochilishi, amal emas
    private static final Set<String> SKIP = Set.of("POST /api/auth/refresh", "POST /api/errors", "POST /api/visits");

    private final AuditService auditService;

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response, Object handler, Exception ex) {
        if (ex != null || response.getStatus() >= 400 || !CHANGES.contains(request.getMethod())) return;
        if (request.getAttribute(AuditService.LOGGED_ATTRIBUTE) != null) return; // o'z yozuvi bor
        Object pattern = request.getAttribute(HandlerMapping.BEST_MATCHING_PATTERN_ATTRIBUTE);
        if (!(pattern instanceof String route) || !route.startsWith("/api/")) return;
        String key = request.getMethod() + " " + route;
        if (SKIP.contains(key)) return;
        try {
            AuditAction action = actionFor(route);
            Long id = entityId(request);
            boolean signedIn = SecurityContextHolder.getContext().getAuthentication() != null
                    && SecurityContextHolder.getContext().getAuthentication().getPrincipal() instanceof CurrentUser;
            if (signedIn) {
                auditService.log(action, null, id, key);
            } else {
                auditService.logGuest(action, null, id, key);
            }
        } catch (RuntimeException e) {
            // Jurnal yozilmasa ham foydalanuvchining amali bekor bo'lmaydi
            log.warn("Jurnalga yozib bo'lmadi: {} ({})", key, e.getMessage());
        }
    }

    /** Yo'ldagi obyekt raqami: avval {id}, bo'lmasa birinchi sonli o'zgaruvchi (appointmentId, doctorId...). */
    @SuppressWarnings("unchecked")
    static Long entityId(HttpServletRequest request) {
        Object vars = request.getAttribute(HandlerMapping.URI_TEMPLATE_VARIABLES_ATTRIBUTE);
        if (!(vars instanceof Map<?, ?> map) || map.isEmpty()) return null;
        Map<String, String> m = (Map<String, String>) map;
        Long id = number(m.get("id"));
        if (id != null) return id;
        for (String v : m.values()) {
            Long n = number(v);
            if (n != null) return n;
        }
        return null;
    }

    private static Long number(String v) {
        if (v == null || v.isEmpty() || v.length() > 18 || !v.chars().allMatch(Character::isDigit)) return null;
        return Long.parseLong(v);
    }

    /** Jurnal sahifasidagi guruh filtri uchun: so'rov yo'liga qarab. */
    static AuditAction actionFor(String route) {
        if (route.startsWith("/api/stock")) return AuditAction.ACTION_STOCK;
        if (route.startsWith("/api/reception/invoices") || route.startsWith("/api/reception/shifts")
                || route.startsWith("/api/admin/payroll")) return AuditAction.ACTION_MONEY;
        if (route.startsWith("/api/reception/crm") || route.startsWith("/api/admin/promos")
                || route.startsWith("/api/admin/reviews") || route.endsWith("/review") || route.endsWith("/survey")) {
            return AuditAction.ACTION_MARKETING;
        }
        if (route.startsWith("/api/auth") || route.startsWith("/api/me/2fa") || route.startsWith("/api/admin/users")
                || route.startsWith("/api/admin/system")) return AuditAction.ACTION_SECURITY;
        if (route.startsWith("/api/lab") || route.startsWith("/api/doctor/patients") || route.startsWith("/api/doctor/templates")
                || route.startsWith("/api/admin/certificates") || route.startsWith("/api/doctor/certificates")
                || route.startsWith("/api/doctor/lab-results") || route.startsWith("/api/doctor/referrals")
                || route.startsWith("/api/doctor/orders") || route.startsWith("/api/appointments/medications")
                || route.startsWith("/api/appointments/health-profile")
                || route.matches("/api/doctor/appointments/\\{[^}]+}/(record|orders|referrals|certificates|lab-results|follow-up)")
                || route.startsWith("/api/reception/appointments/{id}/lab-results")) return AuditAction.ACTION_MEDICAL;
        if (route.startsWith("/api/appointments") || route.startsWith("/api/reception/appointments")
                || route.startsWith("/api/reception/patients") || route.startsWith("/api/doctor/appointments")) {
            return AuditAction.ACTION_APPOINTMENTS;
        }
        if (route.startsWith("/api/admin") || route.startsWith("/api/doctor/requests")) return AuditAction.ACTION_STAFF;
        return AuditAction.ACTION_OTHER;
    }
}
