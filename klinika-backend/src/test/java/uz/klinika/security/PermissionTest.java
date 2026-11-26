package uz.klinika.security;

import org.junit.jupiter.api.Test;
import uz.klinika.user.Permission;
import uz.klinika.user.Role;

import static org.assertj.core.api.Assertions.assertThat;

class PermissionTest {

    @Test
    void adminHasEverythingAndPatientNothing() {
        assertThat(Permission.effective(Role.ADMIN, "")).containsExactlyInAnyOrder(Permission.values());
        assertThat(Permission.effective(Role.PATIENT, "CASH,REPORTS")).isEmpty();
    }

    @Test
    void defaultsKeepPreviousBehaviourAndReportsAreOptIn() {
        assertThat(Permission.effective(Role.RECEPTIONIST, null)).containsExactlyInAnyOrder(
                Permission.APPOINTMENTS, Permission.CASH, Permission.REFUNDS, Permission.PACKAGES, Permission.CRM,
                Permission.STOCK);
        assertThat(Permission.effective(Role.DOCTOR, null)).containsExactly(Permission.STOCK);
        assertThat(Permission.effective(Role.LABORANT, null)).isEmpty();
    }

    @Test
    void storedListIsFilteredByRole() {
        // Shifokorga kassa berib bo'lmaydi, hisobot esa mumkin
        assertThat(Permission.effective(Role.DOCTOR, "CASH,REPORTS,unknown")).containsExactly(Permission.REPORTS);
        assertThat(Permission.effective(Role.RECEPTIONIST, "")).isEmpty();
        assertThat(Permission.format(Permission.parse("crm, cash"))).isEqualTo("CASH,CRM");
    }
}
