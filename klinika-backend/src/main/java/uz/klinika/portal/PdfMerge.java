package uz.klinika.portal;

import com.lowagie.text.Document;
import com.lowagie.text.Image;
import com.lowagie.text.PageSize;
import com.lowagie.text.pdf.PdfCopy;
import com.lowagie.text.pdf.PdfReader;
import com.lowagie.text.pdf.PdfWriter;

import java.io.ByteArrayOutputStream;

/** PDF'larni birlashtirish: tayyor PDF sahifalarini nusxalash va rasmni alohida A4 sahifaga joylash. */
final class PdfMerge {

    private PdfMerge() {
    }

    static void append(PdfCopy copy, byte[] pdfBytes) throws Exception {
        PdfReader reader = new PdfReader(pdfBytes);
        for (int i = 1; i <= reader.getNumberOfPages(); i++) {
            copy.addPage(copy.getImportedPage(reader, i));
        }
        copy.freeReader(reader);
        reader.close();
    }

    static byte[] imagePage(byte[] imageBytes) throws Exception {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        Document document = new Document(PageSize.A4, 36, 36, 36, 36);
        PdfWriter.getInstance(document, out);
        document.open();
        Image image = Image.getInstance(imageBytes);
        image.scaleToFit(PageSize.A4.getWidth() - 72, PageSize.A4.getHeight() - 72);
        document.add(image);
        document.close();
        return out.toByteArray();
    }
}
