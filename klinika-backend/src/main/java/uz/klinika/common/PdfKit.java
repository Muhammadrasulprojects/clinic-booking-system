package uz.klinika.common;

import com.lowagie.text.Document;
import com.lowagie.text.Element;
import com.lowagie.text.Font;
import com.lowagie.text.Paragraph;
import com.lowagie.text.Phrase;
import com.lowagie.text.Rectangle;
import com.lowagie.text.pdf.BaseFont;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

import java.awt.Color;
import java.io.InputStream;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/**
 * PDF hujjatlar uchun umumiy shriftlar, ranglar va kichik bloklar (sarlavha, ma'lumot qatori, jadval katagi).
 * Shrift bir marta yuklanadi va hujjat ichiga joylashtiriladi: o'zbek lotin va kirill harflari har qanday
 * kompyuterda to'g'ri ko'rinadi.
 */
@Component
public class PdfKit {

    public static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd.MM.yyyy", Locale.ROOT);
    public static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm", Locale.ROOT);
    public static final Color LINE = new Color(200, 210, 206);
    public static final Color HEAD_BG = new Color(227, 240, 236);
    public static final Color MUTED = new Color(90, 110, 105);
    public static final Color DANGER = new Color(170, 40, 40);

    /** Asosiy shriftlar: boshqa o'lchamlar kerak bo'lsa, new Font(kit.regular, 9) kabi. */
    public final BaseFont regular;
    public final BaseFont bold;
    public final Font title;
    public final Font heading;
    public final Font label;
    public final Font text;
    public final Font textBold;
    public final Font small;
    public final Font danger;

    public PdfKit() {
        this.regular = loadFont("fonts/DejaVuSans.ttf");
        this.bold = loadFont("fonts/DejaVuSans-Bold.ttf");
        this.title = new Font(bold, 15);
        this.heading = new Font(bold, 11);
        this.label = new Font(regular, 8.5f, Font.NORMAL, MUTED);
        this.text = new Font(regular, 10);
        this.textBold = new Font(bold, 10);
        this.small = new Font(regular, 8, Font.NORMAL, MUTED);
        this.danger = new Font(bold, 10, Font.NORMAL, DANGER);
    }

    /** Klinika nomi va manzili: har bir hujjat boshida. */
    public void clinicHeader(Document document, String lang) {
        document.add(new Paragraph(I18n.pick(lang, "BaxaMed klinikasi", "Клиника BaxaMed", "BaxaMed clinic"), title));
        Paragraph address = new Paragraph(I18n.pick(lang,
                "Toshkent, Chilonzor tumani, Bunyodkor shoh ko'chasi, 12   |   +998 71 200 00 00",
                "Ташкент, Чиланзарский район, проспект Бунёдкор, 12   |   +998 71 200 00 00",
                "12 Bunyodkor Avenue, Chilonzor district, Tashkent   |   +998 71 200 00 00"), small);
        address.setSpacingAfter(14);
        document.add(address);
    }

    public Paragraph section(String name) {
        Paragraph h = new Paragraph(name, heading);
        h.setSpacingBefore(14);
        h.setSpacingAfter(6);
        return h;
    }

    /** Ikki ustunli "nom: qiymat" jadvali. */
    public PdfPTable infoTable() {
        PdfPTable info = new PdfPTable(new float[]{1, 3});
        info.setWidthPercentage(100);
        return info;
    }

    public void infoRow(PdfPTable table, String name, String value) {
        PdfPCell left = new PdfPCell(new Phrase(name, label));
        PdfPCell right = new PdfPCell(new Phrase(value, text));
        for (PdfPCell cell : new PdfPCell[]{left, right}) {
            cell.setBorder(Rectangle.BOTTOM);
            cell.setBorderColor(LINE);
            cell.setPaddingTop(5);
            cell.setPaddingBottom(7);
            cell.setPaddingLeft(0);
            table.addCell(cell);
        }
    }

    public PdfPCell cell(String value, Font font) {
        PdfPCell cell = new PdfPCell(new Phrase(value == null ? "-" : value, font));
        cell.setPadding(6);
        cell.setBorderColor(LINE);
        cell.setVerticalAlignment(Element.ALIGN_MIDDLE);
        return cell;
    }

    public PdfPCell headCell(String value) {
        PdfPCell cell = cell(value, textBold);
        cell.setBackgroundColor(HEAD_BG);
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
