package uz.klinika.record;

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
import uz.klinika.common.I18n;
import uz.klinika.common.PdfKit;
import uz.klinika.notification.NotificationTexts;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/**
 * Tibbiy xulosa va retseptni PDF hujjatga aylantiradi (OpenPDF kutubxonasi).
 * Shrift hujjat ichiga joylashtiriladi: o'zbek lotin va kirill harflari har qanday kompyuterda to'g'ri ko'rinadi.
 */
@Service
public class PrescriptionPdfService {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd.MM.yyyy", Locale.ROOT);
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

    public PrescriptionPdfService(Clock clock, PdfKit kit) {
        this.clock = clock;
        BaseFont regular = kit.regular; // shrift bir marta yuklanadi (PdfKit)
        BaseFont bold = kit.bold;
        this.title = new Font(bold, 15);
        this.heading = new Font(bold, 11);
        this.label = new Font(regular, 8.5f, Font.NORMAL, MUTED);
        this.text = new Font(regular, 10);
        this.textBold = new Font(bold, 10);
        this.small = new Font(regular, 8, Font.NORMAL, MUTED);
    }

    public byte[] build(RecordResponse r) {
        try {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            Document document = new Document(PageSize.A4, 48, 48, 44, 44);
            PdfWriter.getInstance(document, out);
            document.open();

            document.add(new Paragraph(L("BaxaMed klinikasi", "Клиника BaxaMed", "BaxaMed clinic"), title));
            Paragraph address = new Paragraph(L("Toshkent, Chilonzor tumani, Bunyodkor shoh ko'chasi, 12   |   +998 71 200 00 00", "Ташкент, Чиланзарский район, проспект Бунёдкор, 12   |   +998 71 200 00 00", "12 Bunyodkor Avenue, Chilonzor district, Tashkent   |   +998 71 200 00 00"), small);
            address.setSpacingAfter(14);
            document.add(address);

            boolean hasDrugs = !r.items().isEmpty();
            Paragraph docTitle = new Paragraph(
                    (hasDrugs ? L("TIBBIY XULOSA VA RETSEPT", "МЕДИЦИНСКОЕ ЗАКЛЮЧЕНИЕ И РЕЦЕПТ", "MEDICAL REPORT AND PRESCRIPTION") : L("TIBBIY XULOSA", "МЕДИЦИНСКОЕ ЗАКЛЮЧЕНИЕ", "MEDICAL REPORT")) + "  № " + String.format("%06d", r.id()), heading);
            docTitle.setSpacingAfter(8);
            document.add(docTitle);

            PdfPTable info = new PdfPTable(new float[]{1, 3});
            info.setWidthPercentage(100);
            infoRow(info, L("Sana", "Дата", "Date"), r.visitAt().format(DATE));
            infoRow(info, L("Bemor", "Пациент", "Patient"), r.patientName());
            infoRow(info, L("Shifokor", "Врач", "Doctor"), r.doctorName() + ", "
                    + NotificationTexts.specialty(r.specialtyName(), I18n.lang()));
            if (r.serviceName() != null) infoRow(info, L("Xizmat", "Услуга", "Service"), r.serviceName());
            if (r.complaints() != null) infoRow(info, L("Shikoyatlar", "Жалобы", "Complaints"), r.complaints());
            if (r.diagnosis() != null) {
                infoRow(info, L("Tashxis", "Диагноз", "Diagnosis"), r.icd10Code() == null ? r.diagnosis() : r.diagnosis() + L(" (XKT-10: ", " (МКБ-10: ", " (ICD-10: ") + r.icd10Code() + ")");
            }
            document.add(info);

            if (hasDrugs) {
                Paragraph h = new Paragraph(L("Retsept", "Рецепт", "Prescription"), heading);
                h.setSpacingBefore(14);
                h.setSpacingAfter(6);
                document.add(h);

                PdfPTable drugs = new PdfPTable(new float[]{0.5f, 3, 1.6f, 3, 1.5f});
                drugs.setWidthPercentage(100);
                drugs.setHeaderRows(1);
                for (String column : new String[]{"№", L("Dori", "Препарат", "Medicine"), L("Doza", "Доза", "Dose"), L("Qabul qilish tartibi", "Как принимать", "How to take"), L("Muddat", "Срок", "Duration")}) {
                    PdfPCell cell = cell(column, textBold);
                    cell.setBackgroundColor(HEAD_BG);
                    drugs.addCell(cell);
                }
                int n = 1;
                for (RecordResponse.Item item : r.items()) {
                    drugs.addCell(cell(String.valueOf(n++), text));
                    drugs.addCell(cell(item.note() == null ? item.drugName() : item.drugName() + "\n" + item.note(), text));
                    drugs.addCell(cell(orDash(item.dosage()), text));
                    drugs.addCell(cell(orDash(item.howOften(I18n.lang())), text));
                    drugs.addCell(cell(orDash(item.howLong(I18n.lang())), text));
                }
                document.add(drugs);
            }

            if (r.recommendations() != null) {
                Paragraph h = new Paragraph(L("Tavsiyalar", "Рекомендации", "Advice"), heading);
                h.setSpacingBefore(14);
                h.setSpacingAfter(4);
                document.add(h);
                document.add(new Paragraph(r.recommendations(), text));
            }

            Paragraph signature = new Paragraph(L("Shifokor: ", "Врач: ", "Doctor: ") + r.doctorName() + L("          Imzo: ______________________", "          Подпись: ______________________", "          Signature: ______________________"), text);
            signature.setSpacingBefore(36);
            document.add(signature);

            if (!r.amendments().isEmpty()) {
                // Tuzatilgan hujjat ekani yashirilmaydi
                RecordResponse.Amendment last = r.amendments().get(r.amendments().size() - 1);
                Paragraph amended = new Paragraph(L("Hujjatga tuzatish kiritilgan: ", "В документ внесено исправление: ", "The document was corrected: ")
                        + last.createdAt().format(DATE_TIME) + ", " + last.editedByName(), small);
                amended.setSpacingBefore(14);
                document.add(amended);
            }

            Paragraph footer = new Paragraph(
                    L("Hujjat BaxaMed tizimida shakllantirildi: ", "Документ сформирован в системе BaxaMed: ", "Document generated by BaxaMed: ") + LocalDateTime.now(clock).format(DATE_TIME)
                            + L(". Dorilarni faqat shifokor ko'rsatmasi bo'yicha qabul qiling.", ". Принимайте лекарства только по назначению врача.", ". Take medicines only as prescribed by a doctor."), small);
            footer.setSpacingBefore(18);
            document.add(footer);

            document.close();
            return out.toByteArray();
        } catch (Exception e) {
            throw new IllegalStateException("PDF hujjatni yaratib bo'lmadi", e);
        }
    }

    private void infoRow(PdfPTable table, String name, String value) {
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

    private PdfPCell cell(String value, Font font) {
        PdfPCell cell = new PdfPCell(new Phrase(value, font));
        cell.setPadding(6);
        cell.setBorderColor(LINE);
        cell.setVerticalAlignment(Element.ALIGN_MIDDLE);
        return cell;
    }

    private static String orDash(String value) {
        return value == null ? "-" : value;
    }


    /** Joriy so'rov tilida matn (Accept-Language: uz/ru/en). */
    private static String L(String uzText, String ruText, String enText) {
        return I18n.pick(I18n.lang(), uzText, ruText, enText);
    }
}
