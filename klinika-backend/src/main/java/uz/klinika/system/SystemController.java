package uz.klinika.system;

import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import uz.klinika.audit.AuditAction;
import uz.klinika.audit.AuditService;

import java.util.Map;

/** Admin → Tizim: zaxira nusxalar va audit arxivi. */
@RestController
@RequiredArgsConstructor
public class SystemController {

    private final BackupStatusService backups;
    private final AuditArchiveService archive;
    private final AuditService auditService;

    @GetMapping("/api/admin/system")
    public Map<String, Object> overview() {
        return Map.of("backups", backups.overview(), "audit", archive.stats());
    }

    /** Backup konteyneri bir daqiqa ichida nusxa olishni boshlaydi. */
    @PostMapping("/api/admin/system/backups/run")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public void runBackup() {
        backups.requestBackup();
        auditService.log(AuditAction.BACKUP_REQUESTED, null, null, null);
    }

    @PostMapping("/api/admin/system/audit/archive")
    public Map<String, Object> archiveNow() {
        int moved = archive.archive();
        return Map.of("moved", moved, "audit", archive.stats());
    }
}
