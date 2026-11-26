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
    void specialtiesStillLoadThroughCache() {
        // Test profilida Redis bo'lmasa ham kesh yuklovchini chaqiradi va natija bir xil chiqadi
        var first = specialtyService.findAll();
        var second = specialtyService.findAll();
        assertThat(first).isNotEmpty();
        assertThat(second).hasSameSizeAs(first);
    }
}
