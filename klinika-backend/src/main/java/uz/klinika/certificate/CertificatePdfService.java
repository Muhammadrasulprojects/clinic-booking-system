package uz.klinika.certificate;

import com.google.zxing.common.BitMatrix;
import com.lowagie.text.Document;
import com.lowagie.text.Element;
import com.lowagie.text.Font;
import com.lowagie.text.Image;
import com.lowagie.text.PageSize;
import com.lowagie.text.Paragraph;
import com.lowagie.text.pdf.BaseFont;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import org.springframework.stereotype.Service;
import uz.klinika.common.I18n;
import uz.klinika.common.PdfKit;
import uz.klinika.common.QrCodes;
import uz.klinika.config.AppProperties;
import uz.klinika.notification.NotificationTexts;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/** Ma'lumotnoma PDF (A5): sarlavha, matn, imzo joyi va haqiqiyligini tekshirish uchun QR-kod. */
@Service
public class CertificatePdfService {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd.MM.yyyy", Locale.ROOT);
    private static final Color MUTED = new Color(90, 110, 105);

    private final AppProperties props;
    private final Font brand;
    private final Font heading;
    private final Font text;
    private final Font textBold;
    private final Font small;

    public CertificatePdfService(AppProperties props, PdfKit kit) {
        this.props = props;
        BaseFont regular = kit.regular; // shrift bir marta yuklanadi (PdfKit)
        BaseFont bold = kit.bold;
        this.brand = new Font(bold, 14);
        this.heading = new Font(bold, 13);
        this.text = new Font(regular, 10.5f);
        this.textBold = new Font(bold, 10.5f);
        this.small = new Font(regular, 7.5f, Font.NORMAL, MUTED);
    }

    public String verifyUrl(Certificate c) {
        return props.mail().siteUrl() + "/verify/" + c.getToken();
    }

    public byte[] build(Certificate c) {
        try {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            Document document = new Document(PageSize.A5, 40, 40, 36, 36);
            PdfWriter.getInstance(document, out);
            document.open();

            String l = c.getLang();
            document.add(new Paragraph(I18n.pick(l, "BaxaMed klinikasi", "Клиника BaxaMed", "BaxaMed clinic"), brand));
            Paragraph address = new Paragraph(I18n.pick(l, "Toshkent, Chilonzor tumani, Bunyodkor shoh ko'chasi, 12",
                    "Ташкент, Чиланзарский район, проспект Бунёдкор, 12", "12 Bunyodkor Avenue, Chilonzor district, Tashkent")
                    + "   |   +998 71 200 00 00", small);
            address.setSpacingAfter(18);
            document.add(address);

            Paragraph title = new Paragraph(c.getTitle().toUpperCase(Locale.ROOT), heading);
            title.setAlignment(Element.ALIGN_CENTER);
            title.setSpacingAfter(2);
            document.add(title);
            Paragraph number = new Paragraph("№ " + c.getNumber() + "   |   " + c.getIssuedAt().format(DATE), small);
            number.setAlignment(Element.ALIGN_CENTER);
            number.setSpacingAfter(16);
            document.add(number);

            Paragraph who = new Paragraph(c.getPersonName(), textBold);
            who.setSpacingAfter(8);
            document.add(who);
            Paragraph body = new Paragraph(c.getBody(), text);
            body.setLeading(16);
            body.setSpacingAfter(14);
            document.add(body);

            PdfPTable footer = new PdfPTable(new float[]{2.2f, 1f});
            footer.setWidthPercentage(100);
            footer.setSpacingBefore(20);
            PdfPCell left = new PdfPCell();
            left.setBorder(0);
            left.addElement(new Paragraph(I18n.pick(l, "Shifokor: ", "Врач: ", "Doctor: ") + c.getDoctorName()
                    + (c.getSpecialty() != null ? " (" + NotificationTexts.specialty(c.getSpecialty(), l) + ")" : ""), text));
            Paragraph sign = new Paragraph(I18n.pick(l, "Imzo: ______________     M.O'.", "Подпись: ______________     М.П.",
                    "Signature: ______________     Stamp"), text);
            sign.setSpacingBefore(18);
            left.addElement(sign);
            Paragraph hint = new Paragraph(I18n.pick(l, "Haqiqiyligini QR-kod orqali tekshiring: ",
                    "Проверьте подлинность по QR-коду: ", "Verify authenticity via the QR code: ") + verifyUrl(c), small);
            hint.setSpacingBefore(10);
            left.addElement(hint);
            footer.addCell(left);

            Image qr = qrImage(verifyUrl(c));
            qr.scaleAbsolute(86, 86);
            PdfPCell right = new PdfPCell(qr);
            right.setBorder(0);
            right.setHorizontalAlignment(Element.ALIGN_RIGHT);
            footer.addCell(right);
            document.add(footer);

            document.close();
            return out.toByteArray();
        } catch (Exception e) {
            throw new IllegalStateException("Ma'lumotnomani PDF qilib bo'lmadi", e);
        }
    }

    static String day(LocalDate d) {
        return d.format(DATE);
    }


    /** QR-kod rasm sifatida (qarang: QrCodes). */
    static Image qrImage(String text) throws Exception {
        BitMatrix m = QrCodes.matrix(text);
        return Image.getInstance(m.getWidth(), m.getHeight(), 1, 1, QrCodes.grayBits(m));
    }
}
