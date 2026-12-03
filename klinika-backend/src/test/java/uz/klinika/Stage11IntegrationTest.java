package uz.klinika;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import uz.klinika.common.BadRequestException;
import uz.klinika.specialty.SpecialtyService;
import uz.klinika.system.AuditArchiveService;
import uz.klinika.system.BackupStatusService;

import java.time.Clock;
import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** 11-bosqich: audit arxivi, zaxira holati, ochiq sahifalar keshi. Docker kerak. */
@SpringBootTest(properties = "app.backup.dir=/nonexistent-backups-dir")
@ActiveProfiles("test")
@Testcontainers
class Stage11IntegrationTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    @Autowired AuditArchiveService archiveService;
    @Autowired BackupStatusService backupStatusService;
    @Autowired SpecialtyService specialtyService;
    @Autowired JdbcTemplate jdbc;
    @Autowired Clock clock;

    @Test
    void oldAuditEntriesMoveToArchiveAndRecentOnesStay() {
        LocalDateTime now = LocalDateTime.now(clock);
        jdbc.update("INSERT INTO audit_log (actor_name, action, details, created_at) VALUES ('t', 'LOGIN', 'eski', ?)",
                now.minusDays(archiveService.retentionDays() + 5));
        jdbc.update("INSERT INTO audit_log (actor_name, action, details, created_at) VALUES ('t', 'LOGIN', 'yangi', ?)",
                now.minusDays(1));
        long archivedBefore = archiveService.stats().archived();

        int moved = archiveService.archive();

        assertThat(moved).isGreaterThanOrEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM audit_log WHERE details = 'eski'", Long.class)).isZero();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM audit_log WHERE details = 'yangi'", Long.class)).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM audit_log_archive WHERE details = 'eski' AND archived_at IS NOT NULL",
                Long.class)).isEqualTo(1);
        var stats = archiveService.stats();
        assertThat(stats.archived()).isEqualTo(archivedBefore + moved);
        assertThat(stats.retentionDays()).isEqualTo(730);
        // Ikkinchi marta: ko'chiriladigan narsa qolmagan
        assertThat(archiveService.archive()).isZero();
    }

    @Test
    void backupStatusWithoutBackupServiceIsReportedNotThrown() {
        var overview = backupStatusService.overview();
        assertThat(overview.available()).isFalse();
        assertThat(overview.files()).isEmpty();
        assertThatThrownBy(() -> backupStatusService.requestBackup()).isInstanceOf(BadRequestException.class);
    }

    @Test
    void backupServiceHeartbeatAndRequestAreReported(@org.junit.jupiter.api.io.TempDir java.nio.file.Path dir) throws Exception {
        var service = new uz.klinika.system.BackupStatusService(dir.toString(), new com.fasterxml.jackson.databind.ObjectMapper(), "Asia/Tashkent");
        assertThat(service.overview().alive()).isNull();
        java.nio.file.Files.writeString(dir.resolve("heartbeat"), "x");
        service.requestBackup();
        var overview = service.overview();
        assertThat(overview.available()).isTrue();
        assertThat(overview.alive()).isTrue();
        assertThat(overview.requested()).isTrue();
        assertThat(overview.requestedAt()).isNotNull();
        // Signal 10 daqiqa oldin bo'lsa: xizmat to'xtagan
        java.nio.file.Files.setLastModifiedTime(dir.resolve("heartbeat"),
                java.nio.file.attribute.FileTime.from(java.time.Instant.now().minusSeconds(600)));
        assertThat(service.overview().alive()).isFalse();
    }

    @Test
    void onlyRealBackupFilesCanBeDownloaded(@org.junit.jupiter.api.io.TempDir java.nio.file.Path dir) throws Exception {
        var service = new uz.klinika.system.BackupStatusService(dir.toString(), new com.fasterxml.jackson.databind.ObjectMapper(), "Asia/Tashkent");
        java.nio.file.Files.createDirectories(dir.resolve("daily"));
        java.nio.file.Files.createDirectories(dir.resolve("weekly"));
        java.nio.file.Files.writeString(dir.resolve("daily/klinika_2026-12-03_023000.dump"), "x");
        java.nio.file.Files.writeString(dir.resolve("weekly/files_2026-11-29_023000.tar.gz"), "x");
        java.nio.file.Files.writeString(dir.resolve("status.json"), "{}");

        assertThat(service.resolve("klinika_2026-12-03_023000.dump")).exists();
        assertThat(service.resolve("files_2026-11-29_023000.tar.gz")).exists();
        for (String bad : new String[]{"../status.json", "..\\status.json", "status.json", "/etc/passwd", "missing.dump", "", null}) {
            org.assertj.core.api.Assertions.assertThatThrownBy(() -> service.resolve(bad))
                    .isInstanceOf(uz.klinika.common.NotFoundException.class);
        }
    }

    @Test
    void specialtiesStillLoadThroughCache() {
        // Test profilida Redis bo'lmasa ham kesh yuklovchini chaqiradi va natija bir xil chiqadi
        var first = specialtyService.findAll();
        var second = specialtyService.findAll();
        assertThat(first).isNotEmpty();
        assertThat(second).hasSameSizeAs(first);
    }
}
