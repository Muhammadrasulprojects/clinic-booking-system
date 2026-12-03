package uz.klinika.system;

import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import uz.klinika.audit.AuditAction;
import uz.klinika.audit.AuditService;

import jakarta.servlet.http.HttpServletResponse;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RequestParam;
import uz.klinika.common.BadRequestException;
import uz.klinika.config.AppProperties;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.Map;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/** Admin → Tizim: zaxira nusxalar va audit arxivi. */
@RestController
@RequiredArgsConstructor
public class SystemController {

    private final BackupStatusService backups;
    private final AuditArchiveService archive;
    private final AuditService auditService;
    private final AppProperties props;

    @org.springframework.beans.factory.annotation.Value("${app.env:dev}")
    private String env;

    @GetMapping("/api/admin/system")
    public Map<String, Object> overview() {
        // compose: sahifadagi buyruqlar shu kompyuterdagi to'plamga mos bo'lsin (server yoki lokal)
        String compose = "production".equalsIgnoreCase(env) ? "docker compose -f docker-compose.prod.yml" : "docker compose";
        return Map.of("backups", backups.overview(), "audit", archive.stats(), "compose", compose);
    }

    /** Backup konteyneri bir daqiqa ichida nusxa olishni boshlaydi. */
    @PostMapping("/api/admin/system/backups/run")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public void runBackup() {
        backups.requestBackup();
        auditService.log(AuditAction.BACKUP_REQUESTED, null, null, null);
    }

    /** Nusxani kompyuterga yoki flesh-xotiraga ko'chirish uchun: bitta tugma bilan yuklab olish. */
    @GetMapping("/api/admin/system/backups/download")
    public ResponseEntity<Resource> download(@RequestParam String name) throws IOException {
        Path file = backups.resolve(name);
        auditService.log(AuditAction.BACKUP_DOWNLOADED, null, null, name);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename(name).build().toString())
                .contentType(MediaType.APPLICATION_OCTET_STREAM)
                .contentLength(Files.size(file))
                .body(new FileSystemResource(file));
    }

    /** Yuklangan fayllar (tahlil natijalari, hujjatlar) bitta ZIP arxivda. Bazadagi nusxa bilan birga saqlang. */
    @GetMapping("/api/admin/system/files.zip")
    public void filesZip(HttpServletResponse response) throws IOException {
        if (!"local".equalsIgnoreCase(props.storage().type())) {
            throw new BadRequestException("Fayllar MinIO'da saqlanadi: ularni MinIO'ning o'zidan nusxalang");
        }
        Path root = Path.of(props.storage().localDir()).toAbsolutePath().normalize();
        String name = "baxamed-fayllar-" + LocalDate.now() + ".zip";
        auditService.log(AuditAction.BACKUP_DOWNLOADED, null, null, name);
        response.setContentType("application/zip");
        response.setHeader(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename(name).build().toString());
        try (ZipOutputStream zip = new ZipOutputStream(response.getOutputStream())) {
            if (Files.isDirectory(root)) {
                try (Stream<Path> walk = Files.walk(root)) {
                    for (Path p : (Iterable<Path>) walk.filter(Files::isRegularFile)::iterator) {
                        zip.putNextEntry(new ZipEntry(root.relativize(p).toString().replace('\\', '/')));
                        Files.copy(p, zip);
                        zip.closeEntry();
                    }
                }
            }
        }
    }

    @PostMapping("/api/admin/system/audit/archive")
    public Map<String, Object> archiveNow() {
        int moved = archive.archive();
        return Map.of("moved", moved, "audit", archive.stats());
    }
}
