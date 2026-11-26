package uz.klinika.billing;

import uz.klinika.common.PdfKit;
import uz.klinika.common.I18n;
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
import org.springframework.stereotype.Service;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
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

    public ReceiptPdfService(Clock clock, PdfKit kit) {
        this.clock = clock;
        BaseFont regular = kit.regular; // shrift bir marta yuklanadi (PdfKit)
        BaseFont bold = kit.bold;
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

            document.add(new Paragraph(L("BaxaMed klinikasi", "Клиника BaxaMed", "BaxaMed clinic"), title));
            Paragraph address = new Paragraph(L("Toshkent, Chilonzor tumani, Bunyodkor shoh ko'chasi, 12   |   +998 71 200 00 00", "Ташкент, Чиланзарский район, проспект Бунёдкор, 12   |   +998 71 200 00 00", "12 Bunyodkor Avenue, Chilonzor district, Tashkent   |   +998 71 200 00 00"), small);
            address.setSpacingAfter(12);
            document.add(address);

            Paragraph h = new Paragraph(L("HISOB-FAKTURA / CHEK  № ", "СЧЁТ-ФАКТУРА / ЧЕК  № ", "INVOICE / RECEIPT  No. ") + String.format("%06d", inv.id()), heading);
            h.setSpacingAfter(6);
            document.add(h);

            PdfPTable info = new PdfPTable(new float[]{1, 2.6f});
            info.setWidthPercentage(100);
            infoRow(info, L("Qabul sanasi", "Дата приёма", "Appointment date"), inv.appointmentAt().format(DATE_TIME));
            infoRow(info, L("Bemor", "Пациент", "Patient"), inv.patientName());
            infoRow(info, L("Shifokor", "Врач", "Doctor"), inv.doctorName());
            infoRow(info, L("Xizmat", "Услуга", "Service"), inv.description());
            if (inv.status() == InvoiceStatus.CANCELLED) {
                infoRow(info, L("Holat", "Статус", "Status"), L("BEKOR QILINGAN", "ОТМЕНЁН", "CANCELLED"));
            }
            document.add(info);

            PdfPTable sums = new PdfPTable(new float[]{2, 1.4f});
            sums.setWidthPercentage(100);
            sums.setSpacingBefore(10);
            sumRow(sums, L("Xizmat narxi", "Стоимость услуги", "Service price"), inv.amount(), false);
            if (inv.discount().signum() > 0) {
                sumRow(sums, L("Chegirma", "Скидка", "Discount"), inv.discount().negate(), false);
            }
            sumRow(sums, L("To'lanishi kerak", "К оплате", "Amount due"), inv.payable(), true);
            sumRow(sums, L("To'langan", "Оплачено", "Paid"), inv.paid(), false);
            sumRow(sums, L("Qoldiq", "Остаток", "Balance"), inv.debt(), true);
            document.add(sums);

            if (inv.payments() != null && !inv.payments().isEmpty()) {
                Paragraph ph = new Paragraph(L("To'lovlar", "Платежи", "Payments"), heading);
                ph.setSpacingBefore(12);
                ph.setSpacingAfter(4);
                document.add(ph);
                PdfPTable pay = new PdfPTable(new float[]{1.7f, 1.2f, 1.4f, 1.8f});
                pay.setWidthPercentage(100);
                for (String c : new String[]{L("Vaqt", "Время", "Time"), L("Turi", "Способ", "Method"), L("Summa", "Сумма", "Amount"), L("Qabul qildi", "Принял", "Received by")}) {
                    PdfPCell cell = cell(c, textBold, Element.ALIGN_LEFT);
                    cell.setBackgroundColor(HEAD_BG);
                    pay.addCell(cell);
                }
                for (PaymentResponse p : inv.payments()) {
                    boolean refund = p.amount().signum() < 0;
                    pay.addCell(cell(p.paidAt().format(DATE_TIME), text, Element.ALIGN_LEFT));
                    pay.addCell(cell(methodName(p.method()) + (refund ? L(" (qaytarish)", " (возврат)", " (refund)") : ""), text, Element.ALIGN_LEFT));
                    pay.addCell(cell(fmt(p.amount()), text, Element.ALIGN_RIGHT));
                    pay.addCell(cell(p.receivedByName(), text, Element.ALIGN_LEFT));
                }
                document.add(pay);
            }

            Paragraph sign = new Paragraph(L("Kassir: ______________________", "Кассир: ______________________", "Cashier: ______________________"), text);
            sign.setSpacingBefore(24);
            document.add(sign);
            Paragraph footer = new Paragraph(L("Hujjat BaxaMed tizimida shakllantirildi: ", "Документ сформирован в системе BaxaMed: ", "Document generated by BaxaMed: ")
                    + LocalDateTime.now(clock).format(DATE_TIME) + L(". Summalar so'mda.", ". Суммы в сумах.", ". Amounts in UZS."), small);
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
            case CASH -> L("Naqd", "Наличные", "Cash");
            case CARD -> L("Karta", "Карта", "Card");
            case TRANSFER -> L("O'tkazma", "Перевод", "Transfer");
            case PACKAGE -> L("Paket", "Пакет", "Package");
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


    /** Joriy so'rov tilida matn (Accept-Language: uz/ru/en). */
    private static String L(String uzText, String ruText, String enText) {
        return I18n.pick(I18n.lang(), uzText, ruText, enText);
    }
}
