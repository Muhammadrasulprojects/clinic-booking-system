package uz.klinika.billing;

import com.lowagie.text.Document;
import com.lowagie.text.Element;
import com.lowagie.text.Font;
import com.lowagie.text.PageSize;
import com.lowagie.text.Paragraph;
import com.lowagie.text.Phrase;
import com.lowagie.text.Rectangle;
import com.lowagie.text.pdf.BaseFont;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.math.BigDecimal;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/** To'lov cheki / hisob-faktura (A5). Shrift hujjatga joylanadi, shuning uchun o'zbek harflari to'g'ri chiqadi. */
@Service
public class ReceiptPdfService {

    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm", Locale.ROOT);
    private static final Color LINE = new Color(200, 210, 206);
    private static final Color HEAD_BG = new Color(227, 240, 236);
    private static final Color MUTED = new Color(90, 110, 105);

    private final Clock clock;
    private final Font title;
    private final Font heading;
    private final Font label;
    private final Font text;
    private final Font textBold;
    private final Font small;
    private final DecimalFormat money;

    public ReceiptPdfService(Clock clock) {
        this.clock = clock;
        BaseFont regular = loadFont("fonts/DejaVuSans.ttf");
        BaseFont bold = loadFont("fonts/DejaVuSans-Bold.ttf");
        this.title = new Font(bold, 14);
        this.heading = new Font(bold, 11);
        this.label = new Font(regular, 8.5f, Font.NORMAL, MUTED);
        this.text = new Font(regular, 9.5f);
        this.textBold = new Font(bold, 9.5f);
        this.small = new Font(regular, 7.5f, Font.NORMAL, MUTED);
        DecimalFormatSymbols sym = new DecimalFormatSymbols(Locale.ROOT);
        sym.setGroupingSeparator(' ');
        this.money = new DecimalFormat("#,##0.##", sym);
    }

    public byte[] build(InvoiceResponse inv) {
        try {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            Document document = new Document(PageSize.A5, 36, 36, 32, 32);
            PdfWriter.getInstance(document, out);
            document.open();

            document.add(new Paragraph("BaxaMed klinikasi", title));
            Paragraph address = new Paragraph("Toshkent, Chilonzor tumani, Bunyodkor shoh ko'chasi, 12   |   +998 71 200 00 00", small);
            address.setSpacingAfter(12);
            document.add(address);

            Paragraph h = new Paragraph("HISOB-FAKTURA / CHEK  № " + String.format("%06d", inv.id()), heading);
            h.setSpacingAfter(6);
            document.add(h);

            PdfPTable info = new PdfPTable(new float[]{1, 2.6f});
            info.setWidthPercentage(100);
            infoRow(info, "Qabul sanasi", inv.appointmentAt().format(DATE_TIME));
            infoRow(info, "Bemor", inv.patientName());
            infoRow(info, "Shifokor", inv.doctorName());
            infoRow(info, "Xizmat", inv.description());
            if (inv.status() == InvoiceStatus.CANCELLED) {
                infoRow(info, "Holat", "BEKOR QILINGAN");
            }
            document.add(info);

            PdfPTable sums = new PdfPTable(new float[]{2, 1.4f});
            sums.setWidthPercentage(100);
            sums.setSpacingBefore(10);
            sumRow(sums, "Xizmat narxi", inv.amount(), false);
            if (inv.discount().signum() > 0) {
                sumRow(sums, "Chegirma", inv.discount().negate(), false);
            }
            sumRow(sums, "To'lanishi kerak", inv.payable(), true);
            sumRow(sums, "To'langan", inv.paid(), false);
            sumRow(sums, "Qoldiq", inv.debt(), true);
            document.add(sums);

            if (inv.payments() != null && !inv.payments().isEmpty()) {
                Paragraph ph = new Paragraph("To'lovlar", heading);
                ph.setSpacingBefore(12);
                ph.setSpacingAfter(4);
                document.add(ph);
                PdfPTable pay = new PdfPTable(new float[]{1.7f, 1.2f, 1.4f, 1.8f});
                pay.setWidthPercentage(100);
                for (String c : new String[]{"Vaqt", "Turi", "Summa", "Qabul qildi"}) {
                    PdfPCell cell = cell(c, textBold, Element.ALIGN_LEFT);
                    cell.setBackgroundColor(HEAD_BG);
                    pay.addCell(cell);
                }
                for (PaymentResponse p : inv.payments()) {
                    boolean refund = p.amount().signum() < 0;
                    pay.addCell(cell(p.paidAt().format(DATE_TIME), text, Element.ALIGN_LEFT));
                    pay.addCell(cell(methodName(p.method()) + (refund ? " (qaytarish)" : ""), text, Element.ALIGN_LEFT));
                    pay.addCell(cell(fmt(p.amount()), text, Element.ALIGN_RIGHT));
                    pay.addCell(cell(p.receivedByName(), text, Element.ALIGN_LEFT));
                }
                document.add(pay);
            }

            Paragraph sign = new Paragraph("Kassir: ______________________", text);
            sign.setSpacingBefore(24);
            document.add(sign);
            Paragraph footer = new Paragraph("Hujjat BaxaMed tizimida shakllantirildi: "
                    + LocalDateTime.now(clock).format(DATE_TIME) + ". Summalar so'mda.", small);
            footer.setSpacingBefore(10);
            document.add(footer);

            document.close();
            return out.toByteArray();
        } catch (Exception e) {
            throw new IllegalStateException("Chekni PDF qilib bo'lmadi", e);
        }
    }

    private String fmt(BigDecimal v) {
        return money.format(v);
    }

    private static String methodName(PaymentMethod m) {
        return switch (m) {
            case CASH -> "Naqd";
            case CARD -> "Karta";
            case TRANSFER -> "O'tkazma";
        };
    }

    private void sumRow(PdfPTable t, String name, BigDecimal value, boolean strong) {
        Font f = strong ? textBold : text;
        PdfPCell left = cell(name, f, Element.ALIGN_LEFT);
        PdfPCell right = cell(fmt(value), f, Element.ALIGN_RIGHT);
        for (PdfPCell c : new PdfPCell[]{left, right}) {
            c.setBorder(Rectangle.BOTTOM);
            t.addCell(c);
        }
    }

    private void infoRow(PdfPTable table, String name, String value) {
        PdfPCell left = new PdfPCell(new Phrase(name, label));
        PdfPCell right = new PdfPCell(new Phrase(value, text));
        for (PdfPCell c : new PdfPCell[]{left, right}) {
            c.setBorder(Rectangle.BOTTOM);
            c.setBorderColor(LINE);
            c.setPaddingTop(4);
            c.setPaddingBottom(5);
            c.setPaddingLeft(0);
            table.addCell(c);
        }
    }

    private PdfPCell cell(String value, Font font, int align) {
        PdfPCell cell = new PdfPCell(new Phrase(value, font));
        cell.setPadding(5);
        cell.setBorderColor(LINE);
        cell.setHorizontalAlignment(align);
        cell.setVerticalAlignment(Element.ALIGN_MIDDLE);
        return cell;
    }

    private static BaseFont loadFont(String path) {
        try (InputStream in = new ClassPathResource(path).getInputStream()) {
            String name = path.substring(path.lastIndexOf('/') + 1);
            return BaseFont.createFont(name, BaseFont.IDENTITY_H, BaseFont.EMBEDDED, true, in.readAllBytes(), null);
        } catch (Exception e) {
            throw new IllegalStateException("PDF shrifti yuklanmadi: " + path, e);
        }
    }
}
