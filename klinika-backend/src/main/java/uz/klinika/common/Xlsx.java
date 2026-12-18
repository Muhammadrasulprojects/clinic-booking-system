package uz.klinika.common;

import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/**
 * Chiroyli Excel fayli (.xlsx), tashqi kutubxonasiz (16.12). CSV o'rniga: sarlavha va davr, klinika yashil rangidagi
 * ustun sarlavhalari, yo'l-yo'l qatorlar, raqamlar "1 234 567" ko'rinishida (Excel'da hisoblasa bo'ladi),
 * mos ustun kengligi, sarlavha qotirilgan va filtr tugmalari. Bir varaqda bir nechta jadval bo'lishi mumkin.
 * Matnlar "inline string" — formula sifatida bajarilmaydi.
 */
public final class Xlsx {

    public static final MediaType TYPE =
            MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");

    private static final int MAX_WIDTH = 60;

    private final String title;
    private final String subtitle;
    private final List<Table> tables = new ArrayList<>();

    private record Table(String caption, List<String> header, List<List<Object>> rows, List<Object> total) {
    }

    private Xlsx(String title, String subtitle) {
        this.title = title;
        this.subtitle = subtitle;
    }

    /** title: fayl sarlavhasi (masalan "BaxaMed: rahbar hisoboti"), subtitle: davr yoki izoh (null bo'lishi mumkin). */
    public static Xlsx of(String title, String subtitle) {
        return new Xlsx(title, subtitle);
    }

    /** "Davr: 01.12.2026 – 17.12.2026 · Yaratildi: 17.12.2026 22:40" (so'rov tilida). */
    public static String subtitle(java.time.LocalDate from, java.time.LocalDate to) {
        DateTimeFormatter d = DateTimeFormatter.ofPattern("dd.MM.yyyy");
        String period = from == null || to == null ? "" : I18n.tr("Davr") + ": " + from.format(d) + " – " + to.format(d) + "   ·   ";
        return period + I18n.tr("Yaratildi") + ": "
                + LocalDateTime.now(java.time.ZoneId.of("Asia/Tashkent")).format(DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm"));
    }

    /** Sarlavhalarni so'rov tiliga o'giradi (o'zbekcha matn kalit). */
    public static List<String> tr(List<String> texts) {
        return texts.stream().map(I18n::tr).toList();
    }

    public Xlsx table(List<String> header, List<List<Object>> rows) {
        return table(null, header, rows, null);
    }

    /** caption: jadval nomi (bir nechta jadval bo'lsa), total: oxirgi "Jami" qatori (null bo'lishi mumkin). */
    public Xlsx table(String caption, List<String> header, List<List<Object>> rows, List<Object> total) {
        tables.add(new Table(caption, header, rows, total));
        return this;
    }

    public ResponseEntity<byte[]> response(String fileName) {
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename(fileName, StandardCharsets.UTF_8).build().toString())
                .header("X-Content-Type-Options", "nosniff")
                .contentType(TYPE)
                .body(toBytes());
    }

    // =====================================================================

    public byte[] toBytes() {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (ZipOutputStream zip = new ZipOutputStream(out, StandardCharsets.UTF_8)) {
            put(zip, "[Content_Types].xml", CONTENT_TYPES);
            put(zip, "_rels/.rels", ROOT_RELS);
            put(zip, "docProps/core.xml", core());
            put(zip, "docProps/app.xml", APP);
            put(zip, "xl/workbook.xml", workbook());
            put(zip, "xl/_rels/workbook.xml.rels", WORKBOOK_RELS);
            put(zip, "xl/styles.xml", STYLES);
            put(zip, "xl/worksheets/sheet1.xml", sheet());
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return out.toByteArray();
    }

    // Uslublar (styles.xml dagi cellXfs tartibi)
    private static final int S_TITLE = 1, S_SUBTITLE = 2, S_HEAD = 3, S_TEXT = 4, S_INT = 5, S_DEC = 6,
            S_TEXT_Z = 7, S_INT_Z = 8, S_DEC_Z = 9, S_TOTAL_TEXT = 10, S_TOTAL_INT = 11, S_TOTAL_DEC = 12, S_CAPTION = 13;

    private String sheet() {
        int cols = tables.stream().mapToInt(t -> t.header().size()).max().orElse(1);
        int[] width = new int[cols];
        for (Table t : tables) {
            for (int c = 0; c < t.header().size(); c++) width[c] = Math.max(width[c], len(t.header().get(c)) + 2);
            for (List<Object> row : t.rows()) {
                for (int c = 0; c < Math.min(row.size(), cols); c++) width[c] = Math.max(width[c], len(display(row.get(c))) + 2);
            }
        }
        StringBuilder rowsXml = new StringBuilder();
        int r = 1;
        rowsXml.append(row(r++, List.of(cell(1, 0, title, S_TITLE)), 24));
        if (subtitle != null) rowsXml.append(row(r++, List.of(cell(r - 1, 0, subtitle, S_SUBTITLE)), 0));
        r++; // bo'sh qator
        int headerRow = -1;
        int firstHeader = -1;
        int lastRow = r;
        for (Table t : tables) {
            if (t.caption() != null) {
                rowsXml.append(row(r, List.of(cell(r, 0, t.caption(), S_CAPTION)), 20));
                r++;
            }
            headerRow = r;
            if (firstHeader < 0) firstHeader = r;
            List<String> head = new ArrayList<>();
            for (int c = 0; c < t.header().size(); c++) head.add(cell(r, c, t.header().get(c), S_HEAD));
            rowsXml.append(row(r++, head, 22));
            int n = 0;
            for (List<Object> values : t.rows()) {
                boolean zebra = n++ % 2 == 1;
                List<String> cells = new ArrayList<>();
                for (int c = 0; c < values.size(); c++) cells.add(value(r, c, values.get(c), zebra, false));
                rowsXml.append(row(r++, cells, 0));
            }
            lastRow = r - 1; // filtr faqat ma'lumot qatorlariga ("Jami" saralashda pastda qoladi)
            if (t.total() != null) {
                List<String> cells = new ArrayList<>();
                for (int c = 0; c < t.total().size(); c++) cells.add(value(r, c, t.total().get(c), false, true));
                rowsXml.append(row(r++, cells, 0));
            }
            r++; // jadvallar orasida bo'sh qator
        }
        boolean single = tables.size() == 1;
        StringBuilder sb = new StringBuilder(XML)
                .append("<worksheet xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\" ")
                .append("xmlns:r=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships\">");
        sb.append("<sheetViews><sheetView workbookViewId=\"0\" showGridLines=\"0\">");
        if (single && headerRow > 0) {
            sb.append("<pane ySplit=\"").append(headerRow).append("\" topLeftCell=\"A").append(headerRow + 1)
                    .append("\" activePane=\"bottomLeft\" state=\"frozen\"/>")
                    .append("<selection pane=\"bottomLeft\" activeCell=\"A").append(headerRow + 1)
                    .append("\" sqref=\"A").append(headerRow + 1).append("\"/>");
        }
        sb.append("</sheetView></sheetViews>");
        sb.append("<sheetFormatPr defaultRowHeight=\"18\"/>");
        sb.append("<cols>");
        for (int c = 0; c < cols; c++) {
            int w = Math.max(10, Math.min(MAX_WIDTH, width[c]));
            sb.append("<col min=\"").append(c + 1).append("\" max=\"").append(c + 1).append("\" width=\"").append(w)
                    .append("\" customWidth=\"1\"/>");
        }
        sb.append("</cols><sheetData>").append(rowsXml).append("</sheetData>");
        if (single && headerRow > 0 && lastRow > headerRow) {
            sb.append("<autoFilter ref=\"A").append(headerRow).append(':').append(col(cols - 1)).append(lastRow).append("\"/>");
        }
        sb.append("<pageMargins left=\"0.5\" right=\"0.5\" top=\"0.6\" bottom=\"0.6\" header=\"0.3\" footer=\"0.3\"/>")
                .append("<pageSetup orientation=\"landscape\" fitToWidth=\"1\" fitToHeight=\"0\"/>")
                .append("</worksheet>");
        return sb.toString();
    }

    private static String row(int r, List<String> cells, int height) {
        StringBuilder sb = new StringBuilder("<row r=\"").append(r).append('"');
        if (height > 0) sb.append(" ht=\"").append(height).append("\" customHeight=\"1\"");
        sb.append('>');
        cells.forEach(sb::append);
        return sb.append("</row>").toString();
    }

    private static String value(int r, int c, Object v, boolean zebra, boolean total) {
        if (v instanceof Number n) {
            boolean decimal = (n instanceof BigDecimal bd && bd.stripTrailingZeros().scale() > 0)
                    || ((n instanceof Double || n instanceof Float) && n.doubleValue() % 1 != 0);
            int style = total ? (decimal ? S_TOTAL_DEC : S_TOTAL_INT)
                    : decimal ? (zebra ? S_DEC_Z : S_DEC) : (zebra ? S_INT_Z : S_INT);
            String text = n instanceof BigDecimal bd ? bd.toPlainString() : String.valueOf(n);
            return "<c r=\"" + ref(r, c) + "\" s=\"" + style + "\"><v>" + text + "</v></c>";
        }
        return cell(r, c, v == null ? "" : v.toString(), total ? S_TOTAL_TEXT : zebra ? S_TEXT_Z : S_TEXT);
    }

    private static String cell(int r, int c, String text, int style) {
        if (text == null || text.isEmpty()) return "<c r=\"" + ref(r, c) + "\" s=\"" + style + "\"/>";
        return "<c r=\"" + ref(r, c) + "\" s=\"" + style + "\" t=\"inlineStr\"><is><t xml:space=\"preserve\">"
                + esc(text) + "</t></is></c>";
    }

    private static String display(Object v) {
        if (v == null) return "";
        if (v instanceof BigDecimal bd) return String.format("%,.0f", bd);
        if (v instanceof Number n) return String.format("%,.1f", n.doubleValue());
        return v.toString();
    }

    private static int len(String s) {
        int max = 0;
        for (String line : s.split("\n")) max = Math.max(max, line.length());
        return max;
    }

    static String ref(int r, int c) {
        return col(c) + r;
    }

    static String col(int c) {
        StringBuilder sb = new StringBuilder();
        int n = c + 1;
        while (n > 0) {
            int m = (n - 1) % 26;
            sb.insert(0, (char) ('A' + m));
            n = (n - 1) / 26;
        }
        return sb.toString();
    }

    static String esc(String s) {
        StringBuilder sb = new StringBuilder(s.length());
        for (char ch : s.toCharArray()) {
            switch (ch) {
                case '&' -> sb.append("&amp;");
                case '<' -> sb.append("&lt;");
                case '>' -> sb.append("&gt;");
                case '"' -> sb.append("&quot;");
                default -> {
                    // XML 1.0 da ruxsat etilmagan boshqaruv belgilari tashlab yuboriladi
                    if (ch >= 0x20 || ch == '\n' || ch == '\t' || ch == '\r') sb.append(ch);
                }
            }
        }
        return sb.toString();
    }

    private String workbook() {
        // Varaq nomi: 31 belgigacha, []:*?/\ belgilarisiz, boshida va oxirida apostrof bo'lmaydi (Excel qoidasi)
        String plain = (title.length() > 31 ? title.substring(0, 31) : title).replaceAll("[\\[\\]:*?/\\\\]", " ")
                .replaceAll("^'+|'+$", "").trim();
        String name = esc(plain);
        return XML + "<workbook xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\" "
                + "xmlns:r=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships\">"
                + "<sheets><sheet name=\"" + (name.isBlank() ? "BaxaMed" : name) + "\" sheetId=\"1\" r:id=\"rId1\"/></sheets></workbook>";
    }

    private String core() {
        String now = LocalDateTime.now().format(DateTimeFormatter.ISO_LOCAL_DATE_TIME).substring(0, 19) + "Z";
        return XML + "<cp:coreProperties xmlns:cp=\"http://schemas.openxmlformats.org/package/2006/metadata/core-properties\" "
                + "xmlns:dc=\"http://purl.org/dc/elements/1.1/\" xmlns:dcterms=\"http://purl.org/dc/terms/\" "
                + "xmlns:xsi=\"http://www.w3.org/2001/XMLSchema-instance\">"
                + "<dc:title>" + esc(title) + "</dc:title><dc:creator>BaxaMed</dc:creator>"
                + "<dcterms:created xsi:type=\"dcterms:W3CDTF\">" + now + "</dcterms:created></cp:coreProperties>";
    }

    private static void put(ZipOutputStream zip, String name, String content) throws IOException {
        zip.putNextEntry(new ZipEntry(name));
        zip.write(content.getBytes(StandardCharsets.UTF_8));
        zip.closeEntry();
    }

    private static final String XML = "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>";

    private static final String CONTENT_TYPES = XML
            + "<Types xmlns=\"http://schemas.openxmlformats.org/package/2006/content-types\">"
            + "<Default Extension=\"rels\" ContentType=\"application/vnd.openxmlformats-package.relationships+xml\"/>"
            + "<Default Extension=\"xml\" ContentType=\"application/xml\"/>"
            + "<Override PartName=\"/xl/workbook.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml\"/>"
            + "<Override PartName=\"/xl/worksheets/sheet1.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml\"/>"
            + "<Override PartName=\"/xl/styles.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml\"/>"
            + "<Override PartName=\"/docProps/core.xml\" ContentType=\"application/vnd.openxmlformats-package.core-properties+xml\"/>"
            + "<Override PartName=\"/docProps/app.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.extended-properties+xml\"/>"
            + "</Types>";

    private static final String ROOT_RELS = XML
            + "<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">"
            + "<Relationship Id=\"rId1\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument\" Target=\"xl/workbook.xml\"/>"
            + "<Relationship Id=\"rId2\" Type=\"http://schemas.openxmlformats.org/package/2006/relationships/metadata/core-properties\" Target=\"docProps/core.xml\"/>"
            + "<Relationship Id=\"rId3\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/extended-properties\" Target=\"docProps/app.xml\"/>"
            + "</Relationships>";

    private static final String APP = XML
            + "<Properties xmlns=\"http://schemas.openxmlformats.org/officeDocument/2006/extended-properties\">"
            + "<Application>BaxaMed</Application></Properties>";

    private static final String WORKBOOK_RELS = XML
            + "<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">"
            + "<Relationship Id=\"rId1\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet\" Target=\"worksheets/sheet1.xml\"/>"
            + "<Relationship Id=\"rId2\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles\" Target=\"styles.xml\"/>"
            + "</Relationships>";

    // Ranglar: klinika yashili 1F6B5C, yo'l-yo'l qator F3F8F6, chiziq D9E3DF, sarlavha matni 14302B, izoh 6B7B76
    private static final String STYLES = XML
            + "<styleSheet xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\">"
            + "<numFmts count=\"2\"><numFmt numFmtId=\"164\" formatCode=\"#,##0\"/><numFmt numFmtId=\"165\" formatCode=\"#,##0.0#\"/></numFmts>"
            + "<fonts count=\"6\">"
            + "<font><sz val=\"11\"/><color rgb=\"FF14302B\"/><name val=\"Calibri\"/><family val=\"2\"/></font>"
            + "<font><b/><sz val=\"11\"/><color rgb=\"FFFFFFFF\"/><name val=\"Calibri\"/><family val=\"2\"/></font>"
            + "<font><b/><sz val=\"16\"/><color rgb=\"FF1F6B5C\"/><name val=\"Calibri\"/><family val=\"2\"/></font>"
            + "<font><sz val=\"10\"/><color rgb=\"FF6B7B76\"/><name val=\"Calibri\"/><family val=\"2\"/></font>"
            + "<font><b/><sz val=\"11\"/><color rgb=\"FF14302B\"/><name val=\"Calibri\"/><family val=\"2\"/></font>"
            + "<font><b/><sz val=\"12\"/><color rgb=\"FF1F6B5C\"/><name val=\"Calibri\"/><family val=\"2\"/></font>"
            + "</fonts>"
            + "<fills count=\"5\">"
            + "<fill><patternFill patternType=\"none\"/></fill>"
            + "<fill><patternFill patternType=\"gray125\"/></fill>"
            + "<fill><patternFill patternType=\"solid\"><fgColor rgb=\"FF1F6B5C\"/><bgColor indexed=\"64\"/></patternFill></fill>"
            + "<fill><patternFill patternType=\"solid\"><fgColor rgb=\"FFF3F8F6\"/><bgColor indexed=\"64\"/></patternFill></fill>"
            + "<fill><patternFill patternType=\"solid\"><fgColor rgb=\"FFE3F1EC\"/><bgColor indexed=\"64\"/></patternFill></fill>"
            + "</fills>"
            + "<borders count=\"3\">"
            + "<border><left/><right/><top/><bottom/><diagonal/></border>"
            + "<border><left/><right/><top/><bottom style=\"thin\"><color rgb=\"FFD9E3DF\"/></bottom><diagonal/></border>"
            + "<border><left/><right/><top style=\"medium\"><color rgb=\"FF1F6B5C\"/></top><bottom/><diagonal/></border>"
            + "</borders>"
            + "<cellStyleXfs count=\"1\"><xf numFmtId=\"0\" fontId=\"0\" fillId=\"0\" borderId=\"0\"/></cellStyleXfs>"
            + "<cellXfs count=\"14\">"
            + "<xf numFmtId=\"0\" fontId=\"0\" fillId=\"0\" borderId=\"0\" xfId=\"0\"/>"                                   // 0
            + "<xf numFmtId=\"0\" fontId=\"2\" fillId=\"0\" borderId=\"0\" xfId=\"0\" applyFont=\"1\"/>"                   // 1 sarlavha
            + "<xf numFmtId=\"0\" fontId=\"3\" fillId=\"0\" borderId=\"0\" xfId=\"0\" applyFont=\"1\"/>"                   // 2 izoh
            + "<xf numFmtId=\"0\" fontId=\"1\" fillId=\"2\" borderId=\"0\" xfId=\"0\" applyFont=\"1\" applyFill=\"1\" applyAlignment=\"1\">"
            + "<alignment vertical=\"center\" wrapText=\"1\"/></xf>"                                                        // 3 ustun sarlavhasi
            + "<xf numFmtId=\"0\" fontId=\"0\" fillId=\"0\" borderId=\"1\" xfId=\"0\" applyBorder=\"1\" applyAlignment=\"1\"><alignment vertical=\"center\" wrapText=\"1\"/></xf>" // 4
            + "<xf numFmtId=\"164\" fontId=\"0\" fillId=\"0\" borderId=\"1\" xfId=\"0\" applyNumberFormat=\"1\" applyBorder=\"1\" applyAlignment=\"1\"><alignment vertical=\"center\"/></xf>"  // 5
            + "<xf numFmtId=\"165\" fontId=\"0\" fillId=\"0\" borderId=\"1\" xfId=\"0\" applyNumberFormat=\"1\" applyBorder=\"1\" applyAlignment=\"1\"><alignment vertical=\"center\"/></xf>"  // 6
            + "<xf numFmtId=\"0\" fontId=\"0\" fillId=\"3\" borderId=\"1\" xfId=\"0\" applyFill=\"1\" applyBorder=\"1\" applyAlignment=\"1\"><alignment vertical=\"center\" wrapText=\"1\"/></xf>" // 7
            + "<xf numFmtId=\"164\" fontId=\"0\" fillId=\"3\" borderId=\"1\" xfId=\"0\" applyNumberFormat=\"1\" applyFill=\"1\" applyBorder=\"1\" applyAlignment=\"1\"><alignment vertical=\"center\"/></xf>" // 8
            + "<xf numFmtId=\"165\" fontId=\"0\" fillId=\"3\" borderId=\"1\" xfId=\"0\" applyNumberFormat=\"1\" applyFill=\"1\" applyBorder=\"1\" applyAlignment=\"1\"><alignment vertical=\"center\"/></xf>" // 9
            + "<xf numFmtId=\"0\" fontId=\"4\" fillId=\"4\" borderId=\"2\" xfId=\"0\" applyFont=\"1\" applyFill=\"1\" applyBorder=\"1\"/>"      // 10 jami
            + "<xf numFmtId=\"164\" fontId=\"4\" fillId=\"4\" borderId=\"2\" xfId=\"0\" applyNumberFormat=\"1\" applyFont=\"1\" applyFill=\"1\" applyBorder=\"1\" applyAlignment=\"1\"><alignment vertical=\"center\"/></xf>" // 11
            + "<xf numFmtId=\"165\" fontId=\"4\" fillId=\"4\" borderId=\"2\" xfId=\"0\" applyNumberFormat=\"1\" applyFont=\"1\" applyFill=\"1\" applyBorder=\"1\" applyAlignment=\"1\"><alignment vertical=\"center\"/></xf>" // 12
            + "<xf numFmtId=\"0\" fontId=\"5\" fillId=\"0\" borderId=\"0\" xfId=\"0\" applyFont=\"1\"/>"                   // 13 jadval nomi
            + "</cellXfs>"
            + "<cellStyles count=\"1\"><cellStyle name=\"Normal\" xfId=\"0\" builtinId=\"0\"/></cellStyles>"
            + "</styleSheet>";
}
