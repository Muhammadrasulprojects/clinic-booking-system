package uz.klinika.system;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import uz.klinika.common.BadRequestException;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

/**
 * Zaxira nusxalar holati. Nusxani backend emas, alohida "backup" konteyneri oladi (docker-compose.yml, backup/):
 * pg_dump + tiklash sinovi + yuklangan fayllar. U natijani /backups/status.json'ga yozadi, backend shu papkani
 * faqat o'qiydi. "Hozir nusxa olish" tugmasi /backups/request faylini yaratadi: backup konteyneri uni har
 * daqiqada tekshiradi. Shu tufayli backend konteynerida pg_dump yoki bazaning superuser huquqi kerak emas.
 */
@Slf4j
@Service
public class BackupStatusService {

    private final Path dir;
    private final ObjectMapper objectMapper;
    private final ZoneId zone;

    public BackupStatusService(@Value("${app.backup.dir:/backups}") String dir, ObjectMapper objectMapper,
                               @Value("${app.zone:Asia/Tashkent}") String zone) {
        this.dir = Path.of(dir);
        this.objectMapper = objectMapper;
        this.zone = ZoneId.of(zone);
    }

    public record BackupFile(String name, String kind, long sizeBytes, LocalDateTime createdAt) {
    }

    /**
     * available=false: backup konteyneri ulanmagan (papka yo'q). last: oxirgi urinish natijasi.
     * alive: xizmat oxirgi {@value #ALIVE_MINUTES} daqiqada signal bergan (null: eski versiya, signal yozmaydi).
     * requestedAt: "Hozir nusxa olish" bosilgan, lekin xizmat hali olmagan vaqt.
     */
    public record Overview(boolean available, boolean requested, Map<String, Object> last, List<BackupFile> files,
                           long totalBytes, Boolean alive, LocalDateTime heartbeatAt, LocalDateTime requestedAt) {
    }

    static final int ALIVE_MINUTES = 5;

    private static final java.util.regex.Pattern SAFE_NAME =
            java.util.regex.Pattern.compile("[A-Za-z0-9_.-]{1,120}\\.(dump|tar\\.gz)");

    /**
     * Yuklab olish uchun: faqat daily/, weekly/ yoki monthly/ ichidagi nusxa fayli (nomda "../" va boshqa yo'llar bo'lmaydi).
     */
    public Path resolve(String name) {
        if (name == null || !SAFE_NAME.matcher(name).matches()) {
            throw new uz.klinika.common.NotFoundException("Nusxa topilmadi");
        }
        for (String sub : List.of("daily", "weekly", "monthly")) {
            Path folder = dir.resolve(sub).normalize();
            Path file = folder.resolve(name).normalize();
            if (file.startsWith(folder) && Files.isRegularFile(file)) return file;
        }
        throw new uz.klinika.common.NotFoundException("Nusxa topilmadi");
    }

    public Overview overview() {
        if (!Files.isDirectory(dir)) {
            return new Overview(false, false, null, List.of(), 0, null, null, null);
        }
        List<BackupFile> files = new ArrayList<>();
        files.addAll(list("daily"));
        files.addAll(list("weekly"));
        files.addAll(list("monthly"));
        files.sort(Comparator.comparing(BackupFile::createdAt).reversed());
        long total = files.stream().mapToLong(BackupFile::sizeBytes).sum();
        LocalDateTime heartbeat = modified(dir.resolve("heartbeat"));
        LocalDateTime requested = modified(dir.resolve("request"));
        Boolean alive = heartbeat == null ? null
                : heartbeat.isAfter(LocalDateTime.now(zone).minusMinutes(ALIVE_MINUTES));
        return new Overview(true, requested != null, readStatus(), files, total, alive, heartbeat, requested);
    }

    private LocalDateTime modified(Path p) {
        try {
            return Files.exists(p) ? LocalDateTime.ofInstant(Files.getLastModifiedTime(p).toInstant(), zone) : null;
        } catch (IOException e) {
            return null;
        }
    }

    public void requestBackup() {
        if (!Files.isDirectory(dir)) {
            throw new BadRequestException("Zaxira nusxa xizmati ulanmagan: docker compose bilan ishga tushiring");
        }
        try {
            Files.writeString(dir.resolve("request"), Instant.now().toString());
        } catch (IOException e) {
            log.warn("Zaxira so'rovini yozib bo'lmadi: {}", e.getMessage());
            throw new BadRequestException("Zaxira papkasiga yozib bo'lmadi");
        }
    }

    private Map<String, Object> readStatus() {
        Path status = dir.resolve("status.json");
        if (!Files.exists(status)) return null;
        try {
            return objectMapper.readValue(Files.readString(status), new TypeReference<>() {
            });
        } catch (IOException e) {
            log.warn("status.json o'qilmadi: {}", e.getMessage());
            return null;
        }
    }

    private List<BackupFile> list(String kind) {
        Path sub = dir.resolve(kind);
        if (!Files.isDirectory(sub)) return List.of();
        try (Stream<Path> paths = Files.list(sub)) {
            return paths.filter(p -> p.getFileName().toString().endsWith(".dump") || p.getFileName().toString().endsWith(".tar.gz"))
                    .map(p -> {
                        try {
                            return new BackupFile(p.getFileName().toString(), kind, Files.size(p),
                                    LocalDateTime.ofInstant(Files.getLastModifiedTime(p).toInstant(), zone));
                        } catch (IOException e) {
                            return null;
                        }
                    })
                    .filter(f -> f != null)
                    .toList();
        } catch (IOException e) {
            return List.of();
        }
    }
}
