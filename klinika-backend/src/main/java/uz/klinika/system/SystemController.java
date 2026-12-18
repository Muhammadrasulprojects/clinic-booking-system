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
    private final DataInventoryService inventory;
    private final uz.klinika.lab.LabResultService labResults;

    @org.springframework.beans.factory.annotation.Value("${app.env:dev}")
    private String env;

    @GetMapping("/api/admin/system")
    public Map<String, Object> overview() {
        // compose: sahifadagi buyruqlar shu kompyuterdagi to'plamga mos bo'lsin (server yoki lokal)
        String compose = "production".equalsIgnoreCase(env) ? "docker compose -f docker-compose.prod.yml" : "docker compose";
        return Map.of("backups", backups.overview(), "audit", archive.stats(), "compose", compose,
                "data", inventory.inventory());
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

    /**
     * 16.12: bitta tugma — to'liq nusxa: eng oxirgi baza nusxasi, barcha yuklangan fayllar va "qanday tiklash"
     * yo'riqnomasi bitta ZIP faylda. Flesh-xotira yoki Google Drive'ga shu faylning o'zini saqlash kifoya.
     */
    @GetMapping("/api/admin/system/backups/full.zip")
    public void fullZip(HttpServletResponse response) throws IOException {
        BackupStatusService.BackupFile latest = backups.overview().files().stream()
                .filter(f -> f.name().endsWith(".dump") && !f.name().startsWith("before-restore"))
                .findFirst()
                .orElseThrow(() -> new BadRequestException("Hali baza nusxasi yo'q: avval \"Hozir nusxa olish\" tugmasini bosing"));
        Path dump = backups.resolve(latest.name());
        boolean localFiles = "local".equalsIgnoreCase(props.storage().type());
        Path root = Path.of(props.storage().localDir()).toAbsolutePath().normalize();
        String stamp = java.time.LocalDateTime.now().format(java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd_HHmm"));
        String name = "baxamed-toliq-nusxa-" + stamp + ".zip";
        auditService.log(AuditAction.BACKUP_DOWNLOADED, null, null, name);
        response.setContentType("application/zip");
        response.setHeader(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename(name).build().toString());
        try (ZipOutputStream zip = new ZipOutputStream(response.getOutputStream())) {
            zip.setLevel(1); // baza nusxasi allaqachon siqilgan: tez yuklansin
            int files = 0;
            long bytes = 0;
            if (localFiles && Files.isDirectory(root)) {
                try (Stream<Path> walk = Files.walk(root)) {
                    for (Path p : (Iterable<Path>) walk.filter(Files::isRegularFile)::iterator) {
                        zip.putNextEntry(new ZipEntry("fayllar/" + root.relativize(p).toString().replace('\\', '/')));
                        bytes += Files.copy(p, zip);
                        zip.closeEntry();
                        files++;
                    }
                }
            }
            zip.putNextEntry(new ZipEntry("baza/" + latest.name()));
            Files.copy(dump, zip);
            zip.closeEntry();
            zip.putNextEntry(new ZipEntry("OQING-QANDAY-TIKLASH.txt"));
            zip.write(readme(latest, files, bytes, localFiles).getBytes(java.nio.charset.StandardCharsets.UTF_8));
            zip.closeEntry();
        }
    }

    private static String readme(BackupStatusService.BackupFile dump, int files, long bytes, boolean localFiles) {
        return String.join("\r\n",
                "BaxaMed klinikasi - to'liq zaxira nusxa",
                "Yaratilgan: " + java.time.LocalDateTime.now().format(java.time.format.DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm")),
                "",
                "ICHIDA:",
                "  baza/" + dump.name() + "  - butun baza (bemorlar, qabullar, to'lovlar, jurnal...), " + (dump.sizeBytes() / 1024) + " KB",
                localFiles ? "  fayllar/  - yuklangan tahlil natijalari va hujjatlar: " + files + " ta, " + (bytes / 1024) + " KB"
                        : "  fayllar MinIO'da saqlanadi: ularni MinIO'ning o'zidan nusxalang",
                "",
                "BU FAYLDA BEMORLARNING TIBBIY MA'LUMOTLARI BOR. Hech kimga bermang, faqat o'zingizning flesh-xotira",
                "yoki shaxsiy bulutli diskingizda (parol bilan) saqlang.",
                "",
                "QANDAY TIKLANADI (kompyuter buzilsa, yangi kompyuterda):",
                "  1. Saytni odatdagidek o'rnating (deploy\\deploy.ps1), so'ng PowerShell'da klinika-backend papkasiga o'ting.",
                "  2. baza/" + dump.name() + " faylini klinika-backend\\backups\\daily papkasiga ko'chiring.",
                "  3. Buyruqlar:",
                "       docker compose -f docker-compose.prod.yml stop api",
                "       docker compose -f docker-compose.prod.yml exec backup sh /backup/restore.sh " + dump.name(),
                "       docker compose -f docker-compose.prod.yml start api",
                "  4. fayllar/ papkasidagi hamma narsani klinika-files hajmiga qaytaring:",
                "       docker cp fayllar/. baxamed-api:/app/files/",
                "",
                "Tiklashdan oldin hozirgi baza \"before-restore\" nomi bilan alohida saqlanadi: xato bo'lsa ham qaytarish mumkin.",
                "");
    }

    // ---------- 16.12: "o'chirilgan" tahlil fayllari (yo'qolmaydi, admin qaytaradi) ----------

    @GetMapping("/api/admin/system/deleted-files")
    public java.util.List<uz.klinika.lab.LabResultService.DeletedFile> deletedFiles() {
        return labResults.deleted();
    }

    @PostMapping("/api/admin/system/deleted-files/{id}/restore")
    public void restoreFile(@org.springframework.web.bind.annotation.PathVariable Long id) {
        labResults.restore(id);
    }

    @GetMapping("/api/admin/system/deleted-files/{id}/file")
    public ResponseEntity<byte[]> deletedFile(@org.springframework.web.bind.annotation.PathVariable Long id) {
        uz.klinika.lab.LabFile f = labResults.deletedFile(id);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename(f.fileName(),
                        java.nio.charset.StandardCharsets.UTF_8).build().toString())
                .contentType(MediaType.parseMediaType(f.contentType()))
                .body(f.data());
    }

    @PostMapping("/api/admin/system/audit/archive")
    public Map<String, Object> archiveNow() {
        int moved = archive.archive();
        return Map.of("moved", moved, "audit", archive.stats());
    }
}
