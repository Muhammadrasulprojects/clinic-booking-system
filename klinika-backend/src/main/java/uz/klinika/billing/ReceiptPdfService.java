package uz.klinika.billing;

import uz.klinika.common.PdfKit;
import uz.klinika.common.I18n;
import com.lowagie.text.Document;
import com.lowagie.text.Element;
import com.lowagie.text.Font;
import com.lowagie.text.PageSize;
import com.lowagie.text.Paragraph;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import org.springframework.stereotype.Service;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Locale;

/** To'lov cheki / hisob-faktura (A5, 16.10 dizayni): brend tasmasi, ma'lumot kartochkasi, summalar bloki, to'lovlar. */
@Service
public class ReceiptPdfService {

    private final Clock clock;
    private final PdfKit kit;
    private final Font total;
    private final Font totalLabel;
    private final DecimalFormat money;

    public ReceiptPdfService(Clock clock, PdfKit kit) {
        this.clock = clock;
        this.kit = kit;
        this.total = new Font(kit.bold, 12, Font.NORMAL, PdfKit.BRAND_DARK);
        this.totalLabel = new Font(kit.bold, 10, Font.NORMAL, PdfKit.BRAND_DARK);
        DecimalFormatSymbols sym = new DecimalFormatSymbols(Locale.ROOT);
        sym.setGroupingSeparator(' ');
        this.money = new DecimalFormat("#,##0.##", sym);
    }

    public byte[] build(InvoiceResponse inv) {
        try {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            Document document = kit.document(PageSize.A5);
            String lang = I18n.lang();
            kit.writer(document, out, lang);
            document.open();

            kit.title(document, L("Hisob-faktura / chek", "Счёт-фактура / чек", "Invoice / receipt"),
                    "№ " + String.format("%06d", inv.id()) + "   ·   " + LocalDateTime.now(clock).format(PdfKit.DATE_TIME));
            if (inv.status() == InvoiceStatus.CANCELLED) {
                Paragraph cancelled = new Paragraph(kit.badge(L("BEKOR QILINGAN", "ОТМЕНЁН", "CANCELLED"), PdfKit.DANGER));
                cancelled.setSpacingAfter(8);
                document.add(cancelled);
            }

            PdfPTable info = kit.infoTable();
            kit.infoRow(info, L("Qabul sanasi", "Дата приёма", "Appointment date"), inv.appointmentAt().format(PdfKit.DATE_TIME));
            kit.infoRow(info, L("Bemor", "Пациент", "Patient"), inv.patientName(), kit.textBold);
            kit.infoRow(info, L("Shifokor", "Врач", "Doctor"), inv.doctorName());
            kit.infoRow(info, L("Xizmat", "Услуга", "Service"), inv.description());
            document.add(info);

            // Summalar: "To'lanishi kerak" ajratilgan, qoldiq bo'lsa qizil
            PdfPTable sums = new PdfPTable(new float[]{2, 1.4f});
            sums.setWidthPercentage(100);
            sums.setSpacingBefore(12);
            sums.setKeepTogether(true);
            sumRow(sums, L("Xizmat narxi", "Стоимость услуги", "Service price"), fmt(inv.amount()), kit.text, kit.text, null);
            if (inv.discount().signum() > 0) {
                sumRow(sums, L("Chegirma", "Скидка", "Discount"), "− " + fmt(inv.discount()), kit.text, kit.brandBold, null);
            }
            sumRow(sums, L("To'lanishi kerak", "К оплате", "Amount due"), fmt(inv.payable()) + L(" so'm", " сум", " UZS"),
                    totalLabel, total, PdfKit.BRAND_SOFT);
            sumRow(sums, L("To'langan", "Оплачено", "Paid"), fmt(inv.paid()), kit.text, kit.text, null);
            boolean debt = inv.debt().signum() > 0;
            sumRow(sums, L("Qoldiq", "Остаток", "Balance"),
                    debt ? fmt(inv.debt()) : L("To'liq to'langan", "Оплачено полностью", "Paid in full"),
                    kit.textBold, debt ? kit.danger : kit.brandBold, debt ? PdfKit.DANGER_SOFT : null);
            document.add(sums);

            if (inv.payments() != null && !inv.payments().isEmpty()) {
                document.add(kit.section(L("To'lovlar", "Платежи", "Payments")));
                PdfPTable pay = kit.table(new float[]{1.7f, 1.3f, 1.4f, 1.8f}, L("Vaqt", "Время", "Time"),
                        L("Turi", "Способ", "Method"), L("Summa", "Сумма", "Amount"), L("Qabul qildi", "Принял", "Received by"));
                for (PaymentResponse p : inv.payments()) {
                    boolean refund = p.amount().signum() < 0;
                    pay.addCell(kit.cell(p.paidAt().format(PdfKit.DATE_TIME), kit.text));
                    pay.addCell(kit.cell(methodName(p.method()) + (refund ? L(" (qaytarish)", " (возврат)", " (refund)") : ""),
                            refund ? kit.danger : kit.text));
                    pay.addCell(kit.cell(fmt(p.amount()), kit.textBold, Element.ALIGN_RIGHT));
                    pay.addCell(kit.cell(p.receivedByName(), kit.text));
                }
                document.add(pay);
            }

            document.add(kit.signature(lang, L("Kassir", "Кассир", "Cashier"), null));
            document.add(kit.note(L("Hujjat BaxaMed tizimida shakllantirildi: ", "Документ сформирован в системе BaxaMed: ",
                    "Document generated by BaxaMed: ") + LocalDateTime.now(clock).format(PdfKit.DATE_TIME)
                    + L(". Summalar so'mda. Tashrifingiz uchun rahmat!", ". Суммы в сумах. Спасибо за визит!",
                    ". Amounts in UZS. Thank you for your visit!")));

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

    private void sumRow(PdfPTable t, String name, String value, Font nameFont, Font valueFont, Color background) {
        PdfPCell left = kit.cell(name, nameFont);
        PdfPCell right = kit.cell(value, valueFont, Element.ALIGN_RIGHT);
        for (PdfPCell c : new PdfPCell[]{left, right}) {
            if (background != null) c.setBackgroundColor(background);
            c.setPaddingTop(background != null ? 8 : 6);
            c.setPaddingBottom(background != null ? 9 : 7);
            t.addCell(c);
        }
    }

    /** Joriy so'rov tilida matn (Accept-Language: uz/ru/en). */
    private static String L(String uzText, String ruText, String enText) {
        return I18n.pick(I18n.lang(), uzText, ruText, enText);
    }
}
