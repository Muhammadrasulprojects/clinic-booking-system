package uz.klinika.audit;

import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import uz.klinika.common.PageResponse;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

@RestController
@RequiredArgsConstructor
public class AuditController {

    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm:ss");

    private final AuditService auditService;

    /** Masalan: /api/admin/audit?category=SECURITY&actor=ali&from=2026-11-01&page=0 */
    @GetMapping("/api/admin/audit")
    public PageResponse<AuditResponse> list(@RequestParam(required = false) AuditAction action,
                                            @RequestParam(required = false) AuditAction.Category category,
                                            @RequestParam(required = false) String actor,
                                            @RequestParam(required = false) Long actorId,
                                            @RequestParam(required = false) String role,
                                            @RequestParam(required = false) String entityType,
                                            @RequestParam(required = false) Long entityId,
                                            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
                                            @RequestParam(defaultValue = "0") int page,
                                            @RequestParam(defaultValue = "30") int size) {
        return auditService.search(new AuditFilter(action, category, actor, actorId, role, entityType, entityId, from, to),
                page, size);
    }

    /** Amallar ro'yxati guruhlari bilan: filtr menyusini backend bilan bir xil tutish uchun. */
    @GetMapping("/api/admin/audit/actions")
    public List<ActionInfo> actions() {
        return Arrays.stream(AuditAction.values()).map(a -> new ActionInfo(a, a.category())).toList();
    }

    public record ActionInfo(AuditAction action, AuditAction.Category category) {
    }

    /** Excel uchun CSV (oxirgi 10 000 yozuvgacha), xuddi shu filtrlar bilan. */
    @GetMapping("/api/admin/audit/export")
    public ResponseEntity<byte[]> export(@RequestParam(required = false) AuditAction action,
                                         @RequestParam(required = false) AuditAction.Category category,
                                         @RequestParam(required = false) String actor,
                                         @RequestParam(required = false) Long actorId,
                                         @RequestParam(required = false) String role,
                                         @RequestParam(required = false) String entityType,
                                         @RequestParam(required = false) Long entityId,
                                         @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                         @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        List<AuditResponse> entries = auditService.export(
                new AuditFilter(action, category, actor, actorId, role, entityType, entityId, from, to));
        List<List<Object>> rows = new ArrayList<>();
        for (AuditResponse e : entries) {
            rows.add(Arrays.asList(TIME.format(e.createdAt()),
                    e.actorFullName() != null ? e.actorFullName() : e.actorName(), e.actorName(),
                    e.actorRole() == null ? "" : e.actorRole(), e.action().name(),
                    e.entityType() == null ? "" : e.entityType() + (e.entityId() == null ? "" : " #" + e.entityId()),
                    e.details() == null ? "" : e.details(), e.ip() == null ? "" : e.ip()));
        }
        // 16.12: chiroyli Excel (.xlsx); arxivdagi eski yozuvlar ham kiradi
        return uz.klinika.common.Xlsx.of(uz.klinika.common.I18n.tr("BaxaMed: audit jurnali"), uz.klinika.common.Xlsx.subtitle(from, to))
                .table(uz.klinika.common.Xlsx.tr(List.of("Vaqt", "Kim", "Email", "Rol", "Amal", "Obyekt", "Tafsilot", "IP")), rows)
                .response("audit-jurnal-" + LocalDate.now() + ".xlsx");
    }
}
