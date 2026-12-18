package uz.klinika.record;

import com.lowagie.text.Chunk;
import com.lowagie.text.Document;
import com.lowagie.text.Element;
import com.lowagie.text.Font;
import com.lowagie.text.PageSize;
import com.lowagie.text.Paragraph;
import com.lowagie.text.Phrase;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import org.springframework.stereotype.Service;
import uz.klinika.common.I18n;
import uz.klinika.common.PdfKit;
import uz.klinika.notification.NotificationTexts;

import java.io.ByteArrayOutputStream;
import java.time.Clock;
import java.time.LocalDateTime;

/**
 * Tibbiy xulosa va retseptni PDF hujjatga aylantiradi (OpenPDF, 16.10 dizayni): brend tasmasi, bemor kartochkasi,
 * shikoyat, ajratilgan tashxis bloki, "Rp." retsept jadvali, tavsiyalar va imzo joyi.
 * Shrift hujjat ichiga joylashtiriladi: o'zbek lotin va kirill harflari har qanday kompyuterda to'g'ri ko'rinadi.
 */
@Service
public class PrescriptionPdfService {

    private final Clock clock;
    private final PdfKit kit;
    private final Font diagnosis;
    private final Font rx;

    public PrescriptionPdfService(Clock clock, PdfKit kit) {
        this.clock = clock;
        this.kit = kit;
        this.diagnosis = new Font(kit.bold, 11, Font.NORMAL, PdfKit.INK);
        this.rx = new Font(kit.bold, 13, Font.NORMAL, PdfKit.BRAND);
    }

    public byte[] build(RecordResponse r) {
        try {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            Document document = kit.document(PageSize.A4);
            String lang = I18n.lang();
            kit.writer(document, out, lang);
            document.open();

            boolean hasDrugs = !r.items().isEmpty();
            kit.title(document, hasDrugs
                            ? L("Tibbiy xulosa va retsept", "Медицинское заключение и рецепт", "Medical report and prescription")
                            : L("Tibbiy xulosa", "Медицинское заключение", "Medical report"),
                    "№ " + String.format("%06d", r.id()) + "   ·   " + r.visitAt().format(PdfKit.DATE));

            PdfPTable info = kit.infoTable();
            kit.infoRow(info, L("Bemor", "Пациент", "Patient"), r.patientName(), kit.textBold);
            kit.infoRow(info, L("Shifokor", "Врач", "Doctor"), r.doctorName() + ", "
                    + NotificationTexts.specialty(r.specialtyName(), lang));
            kit.infoRow(info, L("Qabul sanasi", "Дата приёма", "Visit date"), r.visitAt().format(PdfKit.DATE_TIME));
            if (r.serviceName() != null) kit.infoRow(info, L("Xizmat", "Услуга", "Service"), r.serviceName());
            document.add(info);

            if (r.complaints() != null) {
                document.add(kit.section(L("Shikoyatlar", "Жалобы", "Complaints")));
                document.add(kit.body(r.complaints()));
            }

            if (r.diagnosis() != null) {
                document.add(kit.section(L("Tashxis", "Диагноз", "Diagnosis")));
                Phrase d = new Phrase(r.diagnosis(), diagnosis);
                if (r.icd10Code() != null) {
                    d.add(new Chunk("   " + L("XKT-10: ", "МКБ-10: ", "ICD-10: ") + r.icd10Code(), kit.brandBold));
                }
                document.add(kit.box(d, PdfKit.BRAND_SOFT, PdfKit.BRAND));
            }

            if (hasDrugs) {
                PdfPTable head = kit.section(L("Retsept", "Рецепт", "Prescription"));
                document.add(head);
                Paragraph mark = new Paragraph("Rp.", rx);
                mark.setSpacingAfter(4);
                document.add(mark);
                PdfPTable drugs = kit.table(new float[]{0.45f, 3, 1.5f, 2.8f, 1.5f}, "№", L("Dori", "Препарат", "Medicine"),
                        L("Doza", "Доза", "Dose"), L("Qabul qilish tartibi", "Как принимать", "How to take"), L("Muddat", "Срок", "Duration"));
                int n = 1;
                for (RecordResponse.Item item : r.items()) {
                    drugs.addCell(kit.cell(String.valueOf(n++), kit.label, Element.ALIGN_CENTER));
                    Phrase drug = new Phrase(item.drugName(), kit.textBold);
                    if (item.note() != null) drug.add(new Chunk("\n" + item.note(), kit.small));
                    PdfPCell drugCell = kit.cell("", kit.text);
                    drugCell.setPhrase(drug);
                    drugs.addCell(drugCell);
                    drugs.addCell(kit.cell(item.dosage(), kit.text));
                    drugs.addCell(kit.cell(item.howOften(lang), kit.text));
                    drugs.addCell(kit.cell(item.howLong(lang), kit.text));
                }
                document.add(drugs);
            }

            if (r.recommendations() != null) {
                document.add(kit.section(L("Tavsiyalar", "Рекомендации", "Advice")));
                document.add(kit.body(r.recommendations()));
            }

            document.add(kit.signature(lang, L("Shifokor", "Врач", "Doctor"), r.doctorName()));

            if (!r.amendments().isEmpty()) {
                // Tuzatilgan hujjat ekani yashirilmaydi
                RecordResponse.Amendment last = r.amendments().get(r.amendments().size() - 1);
                document.add(kit.box(new Phrase(L("Hujjatga tuzatish kiritilgan: ", "В документ внесено исправление: ",
                        "The document was corrected: ") + last.createdAt().format(PdfKit.DATE_TIME) + ", " + last.editedByName(),
                        kit.small), PdfKit.DANGER_SOFT, PdfKit.DANGER));
            }

            document.add(kit.note(L("Hujjat BaxaMed tizimida shakllantirildi: ", "Документ сформирован в системе BaxaMed: ",
                    "Document generated by BaxaMed: ") + LocalDateTime.now(clock).format(PdfKit.DATE_TIME)
                    + L(". Dorilarni faqat shifokor ko'rsatmasi bo'yicha qabul qiling.", ". Принимайте лекарства только по назначению врача.",
                    ". Take medicines only as prescribed by a doctor.")));

            document.close();
            return out.toByteArray();
        } catch (Exception e) {
            throw new IllegalStateException("PDF hujjatni yaratib bo'lmadi", e);
        }
    }

    /** Joriy so'rov tilida matn (Accept-Language: uz/ru/en). */
    private static String L(String uzText, String ruText, String enText) {
        return I18n.pick(I18n.lang(), uzText, ruText, enText);
    }
}
