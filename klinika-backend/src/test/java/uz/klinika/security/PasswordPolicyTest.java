package uz.klinika.security;

import org.junit.jupiter.api.Test;
import uz.klinika.common.BadRequestException;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PasswordPolicyTest {

    @Test
    void acceptsReasonablePassword() {
        assertThatCode(() -> PasswordPolicy.check("Bahor2026kun", "ali@mail.uz", "Ali Valiyev")).doesNotThrowAnyException();
    }

    @Test
    void rejectsShortCommonPersonalAndRepetitive() {
        assertThatThrownBy(() -> PasswordPolicy.check("a1b2", null, null)).isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> PasswordPolicy.check("onlyletters", null, null)).isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> PasswordPolicy.check("Password123", null, null)).isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> PasswordPolicy.check("aaaa1111", null, null)).isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> PasswordPolicy.check("valijon2026", "valijon@mail.uz", null))
                .hasMessageContaining("email");
        assertThatThrownBy(() -> PasswordPolicy.check("Karimova1990", "x@mail.uz", "Dilnoza Karimova"))
                .hasMessageContaining("ism");
    }
}
