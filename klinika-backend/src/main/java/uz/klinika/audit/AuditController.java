package uz.klinika.audit;

import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import uz.klinika.common.PageResponse;

@RestController
@RequiredArgsConstructor
public class AuditController {

    private final AuditService auditService;

    /** Masalan: /api/admin/audit?action=RECORD_AMENDED&page=0 */
    @GetMapping("/api/admin/audit")
    public PageResponse<AuditResponse> list(@RequestParam(required = false) AuditAction action,
                                            @RequestParam(defaultValue = "0") int page,
                                            @RequestParam(defaultValue = "30") int size) {
        return auditService.search(action, page, size);
    }
}
