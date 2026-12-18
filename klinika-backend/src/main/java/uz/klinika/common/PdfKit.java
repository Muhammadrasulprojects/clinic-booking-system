package uz.klinika.common;

import com.google.zxing.common.BitMatrix;
import com.lowagie.text.BadElementException;
import com.lowagie.text.Chunk;
import com.lowagie.text.Document;
import com.lowagie.text.DocumentException;
import com.lowagie.text.Element;
import com.lowagie.text.Font;
import com.lowagie.text.Image;
import com.lowagie.text.Paragraph;
import com.lowagie.text.Phrase;
import com.lowagie.text.Rectangle;
import com.lowagie.text.pdf.BaseFont;
import com.lowagie.text.pdf.ColumnText;
import com.lowagie.text.pdf.PdfContentByte;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfPageEventHelper;
import com.lowagie.text.pdf.PdfTemplate;
import com.lowagie.text.pdf.PdfWriter;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

import java.awt.Color;
import java.io.InputStream;
import java.io.OutputStream;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/**
 * PDF hujjatlarning umumiy dizayni (16.10): har sahifa tepasida klinika brend tasmasi (logotip, nom, telefon),
 * pastida manzil va "Sahifa 1 / 3"; sarlavha, ma'lumot kartochkasi, rangli jadval sarlavhasi, bo'lim chizig'i,
 * imzo bloki va vektor QR-kod (har qanday kattalikda tiniq). Ranglar saytdagi bilan bir xil.
 *
 * Shrift bir marta yuklanadi va hujjat ichiga joylashtiriladi: o'zbek lotin va kirill harflari har qanday
 * kompyuterda to'g'ri ko'rinadi.
 */
@Component
public class PdfKit {

    public static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd.MM.yyyy", Locale.ROOT);
    public static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm", Locale.ROOT);

    public static final Color BRAND = new Color(31, 107, 92);
    public static final Color BRAND_DARK = new Color(18, 70, 60);
    public static final Color BRAND_SOFT = new Color(234, 244, 241);
    public static final Color ACCENT = new Color(126, 200, 182);
    public static final Color INK = new Color(27, 43, 40);
    public static final Color LINE = new Color(214, 224, 220);
    public static final Color HEAD_BG = BRAND;
    public static final Color MUTED = new Color(96, 114, 109);
    public static final Color DANGER = new Color(176, 42, 42);
    public static final Color DANGER_SOFT = new Color(252, 236, 236);

    public final BaseFont regular;
    public final BaseFont bold;
    public final Font docTitle;
    public final Font title;
    public final Font heading;
    public final Font label;
    public final Font text;
    public final Font textBold;
    public final Font small;
    public final Font danger;
    public final Font headWhite;
    public final Font big;
    public final Font brandBold;
    private final Font bandTitle;
    private final Font bandText;
    private final Font bandSmall;
    private final Font footer;

    public PdfKit() {
        this.regular = loadFont("fonts/DejaVuSans.ttf");
        this.bold = loadFont("fonts/DejaVuSans-Bold.ttf");
        this.docTitle = new Font(bold, 16, Font.NORMAL, BRAND_DARK);
        this.title = new Font(bold, 15, Font.NORMAL, BRAND_DARK);
        this.heading = new Font(bold, 11, Font.NORMAL, BRAND_DARK);
        this.label = new Font(regular, 8.5f, Font.NORMAL, MUTED);
        this.text = new Font(regular, 9.8f, Font.NORMAL, INK);
        this.textBold = new Font(bold, 9.8f, Font.NORMAL, INK);
        this.small = new Font(regular, 7.8f, Font.NORMAL, MUTED);
        this.danger = new Font(bold, 9.8f, Font.NORMAL, DANGER);
        this.headWhite = new Font(bold, 8.8f, Font.NORMAL, Color.WHITE);
        this.big = new Font(bold, 13, Font.NORMAL, INK);
        this.brandBold = new Font(bold, 9.8f, Font.NORMAL, BRAND);
        this.bandTitle = new Font(bold, 15, Font.NORMAL, Color.WHITE);
        this.bandText = new Font(bold, 9, Font.NORMAL, Color.WHITE);
        this.bandSmall = new Font(regular, 7.8f, Font.NORMAL, new Color(214, 238, 231));
        this.footer = new Font(regular, 7, Font.NORMAL, MUTED);
    }

    // ---------- Hujjat va sahifa bezagi ----------

    /** Brend tasmasi va pastki qator uchun joy qoldirilgan hujjat. */
    public Document document(Rectangle size) {
        boolean small = size.getWidth() < 500;
        return new Document(size, small ? 34 : 46, small ? 34 : 46, small ? 84 : 96, 52);
    }

    /** Yozuvchi: har sahifaga tepada brend tasmasi, pastda manzil va sahifa raqami chiziladi. */
    public PdfWriter writer(Document document, OutputStream out, String lang) throws DocumentException {
        PdfWriter writer = PdfWriter.getInstance(document, out);
        writer.setPageEvent(new Decor(lang));
        return writer;
    }

    private final class Decor extends PdfPageEventHelper {
        private final String lang;
        private PdfTemplate total;

        Decor(String lang) {
            this.lang = lang;
        }

        @Override
        public void onOpenDocument(PdfWriter writer, Document document) {
            total = writer.getDirectContent().createTemplate(30, 12);
        }

        @Override
        public void onEndPage(PdfWriter writer, Document document) {
            Rectangle page = document.getPageSize();
            float w = page.getWidth();
            float h = page.getHeight();
            boolean compact = w < 500;
            float band = compact ? 56 : 64;
            float left = document.leftMargin();
            float right = w - document.rightMargin();

            PdfContentByte under = writer.getDirectContentUnder();
            under.saveState();
            under.setColorFill(BRAND);
            under.rectangle(0, h - band, w, band);
            under.fill();
            under.setColorFill(ACCENT);
            under.rectangle(0, h - band - 2.5f, w, 2.5f);
            under.fill();
            // Logotip: oq kvadrat ichida klinika xochi (saytdagi belgi)
            float s = compact ? 24 : 28;
            float ly = h - band / 2 - s / 2;
            under.setColorFill(Color.WHITE);
            under.roundRectangle(left, ly, s, s, 6);
            under.fill();
            float bar = s * 0.24f;
            under.setColorFill(BRAND);
            under.rectangle(left + s / 2 - bar / 2, ly + s * 0.2f, bar, s * 0.6f);
            under.rectangle(left + s * 0.2f, ly + s / 2 - bar / 2, s * 0.6f, bar);
            under.fill();
            under.restoreState();

            PdfContentByte over = writer.getDirectContent();
            float mid = h - band / 2;
            ColumnText.showTextAligned(over, Element.ALIGN_LEFT, new Phrase("BaxaMed", bandTitle), left + s + 9, mid - 1, 0);
            ColumnText.showTextAligned(over, Element.ALIGN_LEFT,
                    new Phrase(I18n.pick(lang, "klinikasi", "клиника", "clinic"), bandSmall), left + s + 9, mid - 12, 0);
            ColumnText.showTextAligned(over, Element.ALIGN_RIGHT, new Phrase("+998 71 200 00 00", bandText), right, mid + 1, 0);
            ColumnText.showTextAligned(over, Element.ALIGN_RIGHT, new Phrase("baxamed.uz", bandSmall), right, mid - 10, 0);

            float fy = document.bottomMargin() - 30;
            over.saveState();
            over.setColorStroke(LINE);
            over.setLineWidth(0.6f);
            over.moveTo(left, fy + 11);
            over.lineTo(right, fy + 11);
            over.stroke();
            over.restoreState();
            ColumnText.showTextAligned(over, Element.ALIGN_LEFT, new Phrase(I18n.pick(lang,
                    "Toshkent, Chilonzor tumani, Bunyodkor shoh ko'chasi, 12",
                    "Ташкент, Чиланзарский район, проспект Бунёдкор, 12",
                    "12 Bunyodkor Avenue, Chilonzor district, Tashkent"), footer), left, fy, 0);
            String pageText = I18n.pick(lang, "Sahifa ", "Стр. ", "Page ") + writer.getPageNumber() + " / ";
            float pw = regular.getWidthPoint(pageText, footer.getSize());
            ColumnText.showTextAligned(over, Element.ALIGN_LEFT, new Phrase(pageText, footer), right - 14 - pw, fy, 0);
            over.addTemplate(total, right - 14, fy);
        }

        @Override
        public void onCloseDocument(PdfWriter writer, Document document) {
            total.beginText();
            total.setFontAndSize(regular, 7);
            total.setColorFill(MUTED);
            total.setTextMatrix(0, 0);
            total.showText(String.valueOf(writer.getPageNumber() - 1));
            total.endText();
        }
    }

    // ---------- Bloklar ----------

    /** Hujjat sarlavhasi (rangli, katta) va uning ostida raqam/sana qatori. */
    public void title(Document document, String name, String meta) throws DocumentException {
        Paragraph t = new Paragraph(name, docTitle);
        t.setSpacingAfter(meta == null ? 12 : 2);
        document.add(t);
        if (meta != null) {
            Paragraph m = new Paragraph(meta, label);
            m.setSpacingAfter(12);
            document.add(m);
        }
    }

    /** Eski chaqiriqlar uchun: klinika ma'lumoti endi har sahifaning brend tasmasida. */
    public void clinicHeader(Document document, String lang) {
        // ataylab bo'sh
    }

    /** Bo'lim sarlavhasi: chapda brend rangli chiziq. */
    public PdfPTable section(String name) {
        PdfPTable t = new PdfPTable(1);
        t.setWidthPercentage(100);
        t.setSpacingBefore(14);
        t.setSpacingAfter(6);
        PdfPCell c = new PdfPCell(new Phrase(name, heading));
        c.setUseVariableBorders(true);
        c.setBorder(Rectangle.LEFT);
        c.setBorderWidthLeft(3.2f);
        c.setBorderColorLeft(BRAND);
        c.setPaddingLeft(8);
        c.setPaddingTop(1);
        c.setPaddingBottom(3);
        t.addCell(c);
        return t;
    }

    /** "Nom: qiymat" kartochkasi: chap ustun och yashil fonda. */
    public PdfPTable infoTable() {
        PdfPTable info = new PdfPTable(new float[]{1.15f, 3});
        info.setWidthPercentage(100);
        info.setSpacingAfter(2);
        return info;
    }

    public void infoRow(PdfPTable table, String name, String value) {
        infoRow(table, name, value, text);
    }

    public void infoRow(PdfPTable table, String name, String value, Font valueFont) {
        PdfPCell left = new PdfPCell(new Phrase(name, label));
        left.setBackgroundColor(BRAND_SOFT);
        left.setBorder(Rectangle.BOTTOM);
        left.setBorderColor(Color.WHITE);
        left.setBorderWidth(1.5f);
        PdfPCell right = new PdfPCell(new Phrase(value == null || value.isBlank() ? "-" : value, valueFont));
        right.setBorder(Rectangle.BOTTOM);
        right.setBorderColor(LINE);
        right.setBorderWidth(0.5f);
        for (PdfPCell c : new PdfPCell[]{left, right}) {
            c.setPaddingLeft(8);
            c.setPaddingRight(6);
            c.setPaddingTop(5);
            c.setPaddingBottom(7);
            c.setVerticalAlignment(Element.ALIGN_MIDDLE);
            table.addCell(c);
        }
    }

    public PdfPCell cell(String value, Font font) {
        PdfPCell cell = new PdfPCell(new Phrase(value == null || value.isBlank() ? "-" : value, font));
        cell.setPadding(6);
        cell.setPaddingBottom(7);
        cell.setBorder(Rectangle.BOTTOM);
        cell.setBorderColor(LINE);
        cell.setBorderWidth(0.5f);
        cell.setVerticalAlignment(Element.ALIGN_MIDDLE);
        return cell;
    }

    public PdfPCell cell(String value, Font font, int align) {
        PdfPCell cell = cell(value, font);
        cell.setHorizontalAlignment(align);
        return cell;
    }

    public PdfPCell headCell(String value) {
        PdfPCell cell = new PdfPCell(new Phrase(value, headWhite));
        cell.setBackgroundColor(HEAD_BG);
        cell.setBorder(Rectangle.NO_BORDER);
        cell.setPadding(6);
        cell.setPaddingBottom(7);
        cell.setVerticalAlignment(Element.ALIGN_MIDDLE);
        return cell;
    }

    /** Sarlavha qatori bilan jadval: har sahifada sarlavha takrorlanadi. */
    public PdfPTable table(float[] widths, String... headers) {
        PdfPTable table = new PdfPTable(widths);
        table.setWidthPercentage(100);
        table.setHeaderRows(1);
        for (String h : headers) table.addCell(headCell(h));
        return table;
    }

    /** Ajratilgan matn bloki (och fonda): tashxis, ogohlantirish, izoh. */
    public PdfPTable box(Phrase content, Color background, Color edge) {
        PdfPTable t = new PdfPTable(1);
        t.setWidthPercentage(100);
        t.setSpacingBefore(4);
        t.setSpacingAfter(4);
        PdfPCell c = new PdfPCell(content);
        c.setBackgroundColor(background);
        c.setUseVariableBorders(true);
        c.setBorder(Rectangle.LEFT);
        c.setBorderWidthLeft(3);
        c.setBorderColorLeft(edge);
        c.setPadding(9);
        c.setPaddingBottom(10);
        c.setLeading(0, 1.35f);
        t.addCell(c);
        return t;
    }

    /** Oddiy matn bo'limi (bir necha qatorli bo'lishi mumkin). */
    public Paragraph body(String value) {
        Paragraph p = new Paragraph(value == null ? "-" : value, text);
        p.setLeading(0, 1.4f);
        p.setSpacingAfter(2);
        return p;
    }

    /** Imzo bloki: chapda kim, o'ngda imzo chizig'i va muhr joyi. */
    public PdfPTable signature(String lang, String role, String name) {
        PdfPTable t = new PdfPTable(new float[]{1.4f, 1});
        t.setWidthPercentage(100);
        t.setSpacingBefore(26);
        t.setKeepTogether(true);
        PdfPCell who = new PdfPCell();
        who.setBorder(Rectangle.NO_BORDER);
        who.addElement(new Paragraph(role, label));
        who.addElement(new Paragraph(name == null ? "" : name, textBold));
        t.addCell(who);
        PdfPCell sign = new PdfPCell();
        sign.setBorder(Rectangle.NO_BORDER);
        Paragraph line = new Paragraph("______________________", text);
        line.setAlignment(Element.ALIGN_RIGHT);
        sign.addElement(line);
        Paragraph hint = new Paragraph(I18n.pick(lang, "imzo          M.O'.", "подпись          М.П.", "signature          stamp"), small);
        hint.setAlignment(Element.ALIGN_RIGHT);
        sign.addElement(hint);
        t.addCell(sign);
        return t;
    }

    /** Pastdagi kichik izoh (hujjat qachon tuzilgani va h.k.). */
    public Paragraph note(String value) {
        Paragraph p = new Paragraph(value, small);
        p.setSpacingBefore(14);
        p.setLeading(0, 1.35f);
        return p;
    }

    /** Rangli "belgi" matni, masalan BEKOR QILINGAN. */
    public Chunk badge(String value, Color color) {
        Chunk c = new Chunk(" " + value + " ", new Font(bold, 8, Font.NORMAL, Color.WHITE));
        c.setBackground(color, 1, 2, 1, 2);
        return c;
    }

    /** QR-kod vektor shaklida: chop etilganda ham, kattalashtirilganda ham tiniq. */
    public Image qr(PdfWriter writer, String value, float size) throws BadElementException {
        BitMatrix m = QrCodes.matrix(value);
        int n = m.getWidth();
        float mod = size / n;
        PdfTemplate tpl = writer.getDirectContent().createTemplate(size, size);
        tpl.setColorFill(Color.WHITE);
        tpl.rectangle(0, 0, size, size);
        tpl.fill();
        tpl.setColorFill(Color.BLACK);
        for (int y = 0; y < m.getHeight(); y++) {
            for (int x = 0; x < n; x++) {
                if (m.get(x, y)) tpl.rectangle(x * mod, size - (y + 1) * mod, mod + 0.05f, mod + 0.05f);
            }
        }
        tpl.fill();
        return Image.getInstance(tpl);
    }

    private static BaseFont loadFont(String path) {
        try (InputStream in = new ClassPathResource(path).getInputStream()) {
            String name = path.substring(path.lastIndexOf('/') + 1);
            // IDENTITY_H: Unicode harflar; EMBEDDED: shrift PDF ichiga joylashtiriladi
            return BaseFont.createFont(name, BaseFont.IDENTITY_H, BaseFont.EMBEDDED, true, in.readAllBytes(), null);
        } catch (Exception e) {
            throw new IllegalStateException("PDF shrifti yuklanmadi: " + path, e);
        }
    }
}
