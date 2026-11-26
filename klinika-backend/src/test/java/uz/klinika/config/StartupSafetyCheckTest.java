package uz.klinika.config;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class StartupSafetyCheckTest {

    @Test
    void productionRefusesDefaultSecrets() {
        StartupSafetyCheck check = new StartupSafetyCheck("production", StartupSafetyCheck.DEV_JWT_SECRET,
                StartupSafetyCheck.DEV_ADMIN_PASSWORD, true, "klinika");
        assertThat(check.problems()).hasSize(4);
        assertThatThrownBy(check::check).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void devOnlyWarnsAndSafeProductionPasses() {
        new StartupSafetyCheck("dev", StartupSafetyCheck.DEV_JWT_SECRET, "x", true, "klinika").check();
        StartupSafetyCheck safe = new StartupSafetyCheck("production", "a-very-long-random-secret-value-123456789",
                "S3cure!Admin", false, "strong-db-pass");
        assertThat(safe.problems()).isEmpty();
        safe.check();
    }
}
