package uz.klinika.common;

import org.junit.jupiter.api.Test;
import uz.klinika.notification.NotificationTexts;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

/** Uch tilli xabarlar: lug'at, shablonlar, til aniqlash. Spring'siz tez test. */
class I18nTest {

    @Test
    void translatesExactMessages() {
        assertThat(I18n.tr("Hisob topilmadi", "ru")).isEqualTo("Счёт не найден");
        assertThat(I18n.tr("Hisob topilmadi", "en")).isEqualTo("Invoice not found");
        assertThat(I18n.tr("Hisob topilmadi", "uz")).isEqualTo("Hisob topilmadi");
    }

    @Test
    void fillsTemplatesWithValues() {
        assertThat(I18n.tr("Partiyada faqat 5 qolgan", "en")).isEqualTo("Only 5 left in the batch");
        assertThat(I18n.tr("Omborda yetarli emas. Mavjud: 3 dona", "ru")).isEqualTo("На складе недостаточно. В наличии: 3 dona");
        assertThat(I18n.tr("Qarz: 150 000 so'm", "en")).isEqualTo("Debt: 150 000 UZS");
        // Ichidagi so'z ham lug'atdan o'giriladi, tartib tarjimada o'zgarishi mumkin
        assertThat(I18n.tr("Qabulni kamida 2 soat oldin bekor qilish mumkin", "en"))
                .isEqualTo("Appointments can be cancelled at least 2 hours in advance");
    }

    @Test
    void unknownMessageStaysUzbek() {
        assertThat(I18n.tr("Bunday xabar lug'atda yo'q", "en")).isEqualTo("Bunday xabar lug'atda yo'q");
        assertThat(I18n.tr(null, "en")).isNull();
    }

    @Test
    void parsesAcceptLanguageHeader() {
        assertThat(I18n.normalize("ru-RU,ru;q=0.9,en;q=0.8")).isEqualTo("ru");
        assertThat(I18n.normalize("en")).isEqualTo("en");
        assertThat(I18n.normalize("de-DE,fr")).isEqualTo("uz");
        assertThat(I18n.normalize(null)).isEqualTo("uz");
        assertThat(I18n.safe("xx")).isEqualTo("uz");
    }

    @Test
    void notificationTextsInThreeLanguages() {
        LocalDate d = LocalDate.of(2026, 11, 23);
        assertThat(NotificationTexts.day(d, "uz")).isEqualTo("23-noyabr");
        assertThat(NotificationTexts.day(d, "ru")).isEqualTo("23 ноября");
        assertThat(NotificationTexts.day(d, "en")).isEqualTo("23 November");
        assertThat(NotificationTexts.specialty("Kardiolog", "en")).isEqualTo("Cardiologist");
        assertThat(NotificationTexts.specialty("Urolog", "en")).isEqualTo("Urolog");
        assertThat(NotificationTexts.greeting("Ali", "en")).isEqualTo("Hello, Ali!");
    }
}
