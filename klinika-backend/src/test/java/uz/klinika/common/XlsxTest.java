package uz.klinika.common;

import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

import static org.assertj.core.api.Assertions.assertThat;

class XlsxTest {

    @Test
    void buildsAStyledWorkbookWithEscapedTextAndNumbers() throws IOException {
        byte[] bytes = Xlsx.of("BaxaMed: to'lovlar", "Davr: 01.12.2026 – 17.12.2026")
                .table(null, List.of("Bemor", "Summa"),
                        List.of(Arrays.asList("=HYPERLINK(\"x\") <b>&", new BigDecimal("1250000.00")),
                                Arrays.asList("Ali", 15)),
                        Arrays.asList("Jami", new BigDecimal("1250015")))
                .toBytes();
        Map<String, String> parts = unzip(bytes);
        assertThat(parts).containsKeys("[Content_Types].xml", "xl/workbook.xml", "xl/styles.xml", "xl/worksheets/sheet1.xml");
        String sheet = parts.get("xl/worksheets/sheet1.xml");
        // Matn formula sifatida emas, oddiy matn: xavfli belgilar qochirilgan
        assertThat(sheet).contains("t=\"inlineStr\"", "=HYPERLINK(&quot;x&quot;) &lt;b&gt;&amp;")
                .contains("<v>1250000.00</v>", "<v>15</v>", "state=\"frozen\"", "<autoFilter ref=\"A4:B6\"/>");
        assertThat(parts.get("xl/workbook.xml")).contains("name=\"BaxaMed  to'lovlar\"");
    }

    @Test
    void columnLetters() {
        assertThat(Xlsx.col(0)).isEqualTo("A");
        assertThat(Xlsx.col(25)).isEqualTo("Z");
        assertThat(Xlsx.col(26)).isEqualTo("AA");
        assertThat(Xlsx.ref(4, 1)).isEqualTo("B4");
    }

    private static Map<String, String> unzip(byte[] bytes) throws IOException {
        Map<String, String> out = new HashMap<>();
        try (ZipInputStream zip = new ZipInputStream(new ByteArrayInputStream(bytes))) {
            ZipEntry e;
            while ((e = zip.getNextEntry()) != null) out.put(e.getName(), new String(zip.readAllBytes(), StandardCharsets.UTF_8));
        }
        return out;
    }
}
