package uz.klinika.certificate;

import com.lowagie.text.Chunk;
import com.lowagie.text.Document;
import com.lowagie.text.Element;
import com.lowagie.text.Font;
import com.lowagie.text.Image;
import com.lowagie.text.PageSize;
import com.lowagie.text.Paragraph;
import com.lowagie.text.Phrase;
import com.lowagie.text.Rectangle;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import org.springframework.stereotype.Service;
import uz.klinika.common.I18n;
import uz.klinika.common.PdfKit;
import uz.klinika.config.AppProperties;
import uz.klinika.notification.NotificationTexts;

import java.io.ByteArrayOutputStream;
import java.time.LocalDate;
import java.util.Locale;

/**
 * Ma'lumotnoma PDF (A5, 16.10 dizayni): brend tasmasi, markazdagi sarlavha, kim uchun, matn, amal qilish muddati,
 * imzo/muhr joyi va haqiqiyligini tekshirish uchun katta vektor QR-kod (telefon kamerasi bilan skanerlanadi).
 */
@Service
public class CertificatePdfService {

    private final AppProperties props;
    private final PdfKit kit;
    private final Font heading;
    private final Font person;

    public CertificatePdfService(AppProperties props, PdfKit kit) {
        this.props = props;
        this.kit = kit;
        this.heading = new Font(kit.bold, 15, Font.NORMAL, PdfKit.BRAND_DARK);
        this.person = new Font(kit.bold, 12, Font.NORMAL, PdfKit.INK);
    }

    public String verifyUrl(Certificate c) {
        return props.mail().siteUrl() + "/verify/" + c.getToken();
    }

    public byte[] build(Certificate c) {
        try {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            Document document = kit.document(PageSize.A5);
            String l = c.getLang();
            PdfWriter writer = kit.writer(document, out, l);
            document.open();

            Paragraph title = new Paragraph(c.getTitle().toUpperCase(Locale.ROOT), heading);
            title.setAlignment(Element.ALIGN_CENTER);
            title.setSpacingAfter(3);
            document.add(title);
            Paragraph number = new Paragraph("№ " + c.getNumber() + "   ·   " + c.getIssuedAt().format(PdfKit.DATE), kit.label);
            number.setAlignment(Element.ALIGN_CENTER);
            number.setSpacingAfter(c.getRevokedAt() != null ? 4 : 14);
            document.add(number);
            if (c.getRevokedAt() != null) {
                Paragraph revoked = new Paragraph(kit.badge(I18n.pick(l, "BEKOR QILINGAN", "АННУЛИРОВАНА", "REVOKED"),
                        PdfKit.DANGER));
                revoked.setAlignment(Element.ALIGN_CENTER);
                revoked.setSpacingAfter(12);
                document.add(revoked);
            }

            PdfPTable who = kit.infoTable();
            kit.infoRow(who, I18n.pick(l, "Kimga", "Кому", "Issued to"), c.getPersonName(), person);
            kit.infoRow(who, I18n.pick(l, "Shifokor", "Врач", "Doctor"), c.getDoctorName()
                    + (c.getSpecialty() != null ? ", " + NotificationTexts.specialty(c.getSpecialty(), l) : ""));
            if (c.getValidFrom() != null || c.getValidTo() != null) {
                kit.infoRow(who, I18n.pick(l, "Muddati", "Срок", "Valid"), day(c.getValidFrom()) + " – " + day(c.getValidTo()),
                        kit.textBold);
            }
            document.add(who);

            document.add(kit.box(new Phrase(c.getBody(), kit.text), PdfKit.BRAND_SOFT, PdfKit.BRAND));

            // Pastki qism: chapda imzo va muhr, o'ngda QR-kod
            PdfPTable footer = new PdfPTable(new float[]{1.75f, 1f});
            footer.setWidthPercentage(100);
            footer.setSpacingBefore(18);
            footer.setKeepTogether(true);

            PdfPCell left = new PdfPCell();
            left.setBorder(Rectangle.NO_BORDER);
            left.setVerticalAlignment(Element.ALIGN_BOTTOM);
            left.addElement(new Paragraph(I18n.pick(l, "Shifokor imzosi", "Подпись врача", "Doctor's signature"), kit.label));
            Paragraph line = new Paragraph("_______________________", kit.text);
            line.setSpacingBefore(14);
            left.addElement(line);
            Paragraph stamp = new Paragraph(I18n.pick(l, "M.O'.", "М.П.", "Stamp"), kit.small);
            stamp.setSpacingBefore(4);
            left.addElement(stamp);
            Paragraph hint = new Paragraph(I18n.pick(l,
                    "Haqiqiyligini tekshirish: QR-kodni telefon kamerasi bilan skanerlang yoki havolani oching:",
                    "Проверка подлинности: отсканируйте QR-код камерой телефона или откройте ссылку:",
                    "Check authenticity: scan the QR code with a phone camera or open the link:"), kit.small);
            hint.setSpacingBefore(12);
            left.addElement(hint);
            // 16.11: havola butunligicha bosiladigan (annotatsiya) bo'ladi. Avval matn ustun chetida bo'linib qolar,
            // PDF ko'ruvchi faqat birinchi qatorni havola deb olib, kalitning yarmini ochardi ("topilmadi").
            String url = verifyUrl(c);
            String host = url.replaceFirst("^https?://", "");
            int cut = host.indexOf("/verify/");
            Paragraph link = new Paragraph();
            link.setLeading(11f);
            Chunk head = new Chunk(cut < 0 ? host : host.substring(0, cut + "/verify/".length()), kit.brandBold);
            head.setAnchor(url);
            link.add(head);
            if (cut >= 0) {
                link.add(Chunk.NEWLINE);
                Chunk tail = new Chunk(host.substring(cut + "/verify/".length()),
                        new Font(kit.regular, 8.4f, Font.NORMAL, PdfKit.BRAND));
                tail.setAnchor(url);
                link.add(tail);
            }
            left.addElement(link);
            Paragraph code = new Paragraph(I18n.pick(l, "Raqami: ", "Номер: ", "Number: ") + c.getNumber(), kit.small);
            code.setSpacingBefore(3);
            left.addElement(code);
            footer.addCell(left);

            Image qr = kit.qr(writer, verifyUrl(c), 104);
            qr.setAlignment(Image.MIDDLE);
            PdfPCell right = new PdfPCell();
            right.setBorder(Rectangle.BOX);
            right.setBorderColor(PdfKit.LINE);
            right.setBorderWidth(0.8f);
            right.setPadding(6);
            right.setHorizontalAlignment(Element.ALIGN_CENTER);
            right.addElement(qr);
            Paragraph scan = new Paragraph(I18n.pick(l, "Skanerlang", "Сканируйте", "Scan me"), kit.small);
            scan.setAlignment(Element.ALIGN_CENTER);
            right.addElement(scan);
            footer.addCell(right);
            document.add(footer);

            document.close();
            return out.toByteArray();
        } catch (Exception e) {
            throw new IllegalStateException("Ma'lumotnomani PDF qilib bo'lmadi", e);
        }
    }

    static String day(LocalDate d) {
        return d == null ? "…" : d.format(PdfKit.DATE);
    }
}
