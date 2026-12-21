package uz.klinika.common;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PhonesTest {

    @Test
    void acceptsCommonWritingsAndStoresOneShape() {
        assertThat(Phones.normalize("+998 90 123 45 67", "phone", true)).isEqualTo("+998 90 123 45 67");
        assertThat(Phones.normalize("998901234567", "phone", true)).isEqualTo("+998 90 123 45 67");
        assertThat(Phones.normalize("(90) 123-45-67", "phone", true)).isEqualTo("+998 90 123 45 67");
        assertThat(Phones.normalize(" 33 512 00 11 ", "phone", true)).isEqualTo("+998 33 512 00 11");
        assertThat(Phones.normalize("+998712000000".replace("000000", "345678"), "phone", true)).isEqualTo("+998 71 234 56 78");
        assertThat(Phones.normalize("", "phone", false)).isNull();
    }

    @Test
    void rejectsWrongOrFakeNumbers() {
        for (String bad : new String[]{"12345", "+998 12 345 67 89", "+7 916 123 45 67", "+998 90 123 45 6",
                "+998 90 123 45 678", "+998 90 000 00 00", "+998 90 123 45 67 a", "998+901234567", "+998 90 1234567x"}) {
            assertThat(Phones.valid(bad)).as(bad).isFalse();
        }
        assertThatThrownBy(() -> Phones.normalize(null, "phone", true))
                .isInstanceOfSatisfying(FieldException.class, e -> assertThat(e.getField()).isEqualTo("phone"));
    }

    @Test
    void patientNameNeedsFirstAndLastNameInLetters() {
        assertThat(PersonNames.valid("Ali Valiyev")).isTrue();
        assertThat(PersonNames.valid("  G\u2018ayrat   O\u2019ktamov ")).isTrue();
        assertThat(PersonNames.clean("  Ali   Valiyev ")).isEqualTo("Ali Valiyev");
        assertThat(PersonNames.valid("\u0410\u043b\u0438\u0448\u0435\u0440 \u041d\u0430\u0432\u043e\u0438\u0439")).isTrue();
        assertThat(PersonNames.valid("Ali")).isFalse();
        assertThat(PersonNames.valid("Ali 123")).isFalse();
        assertThat(PersonNames.valid("a@b.uz test")).isFalse();
        assertThat(PersonNames.valid("A B")).isFalse();
    }
}
