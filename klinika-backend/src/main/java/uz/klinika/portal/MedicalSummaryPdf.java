package uz.klinika.portal;

import com.lowagie.text.Document;
import com.lowagie.text.PageSize;
import com.lowagie.text.Paragraph;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import uz.klinika.certificate.CertificateDtos;
import uz.klinika.common.I18n;
import uz.klinika.common.PdfKit;
import uz.klinika.health.HealthDtos;
import uz.klinika.lab.LabResultResponse;
import uz.klinika.labvalue.LabFlag;
import uz.klinika.labvalue.LabValueDtos;
import uz.klinika.medication.MedicationResponse;
import uz.klinika.notification.NotificationTexts;
import uz.klinika.record.RecordResponse;

import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Tibbiy ko'chirma PDF'ini chizadi (uz/ru/en). Ma'lumotni yig'ish va ruxsatni tekshirish
 * {@link MedicalSummaryService}da; bu sinf faqat tayyor ma'lumotdan hujjat yasaydi.
 */
@Component
@RequiredArgsConstructor
class MedicalSummaryPdf {

    private final PdfKit pdf;
    private final Clock clock;

    byte[] render(String lang, MedicalSummaryData d) {
        String personName = d.personName();
        HealthDtos.Response health = d.health();
        List<RecordResponse> records = d.records();
        List<LabValueDtos.Response> values = d.values();
        List<MedicationResponse> medications = d.medications();
        List<CertificateDtos.Response> certificates = d.certificates();
        List<LabResultResponse> files = d.files();
        LocalDate from = d.from();
        LocalDate to = d.to();
        boolean attachments = d.attachments();
        try {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            Document document = new Document(PageSize.A4, 48, 48, 44, 44);
            PdfWriter.getInstance(document, out);
            document.open();
            pdf.clinicHeader(document, lang);

            Paragraph docTitle = new Paragraph(L(lang, "TIBBIY KO'CHIRMA", "МЕДИЦИНСКАЯ ВЫПИСКА", "MEDICAL SUMMARY"), pdf.heading);
            docTitle.setSpacingAfter(8);
            document.add(docTitle);

            PdfPTable info = pdf.infoTable();
            pdf.infoRow(info, L(lang, "Bemor", "Пациент", "Patient"), personName);
            if (health.birthDate() != null) {
                pdf.infoRow(info, L(lang, "Tug'ilgan sana", "Дата рождения", "Date of birth"), health.birthDate().format(PdfKit.DATE));
            }
            pdf.infoRow(info, L(lang, "Davr", "Период", "Period"), period(lang, from, to));
            pdf.infoRow(info, L(lang, "Tuzilgan sana", "Дата составления", "Generated"), LocalDateTime.now(clock).format(PdfKit.DATE_TIME));
            document.add(info);

            // ---- Sog'liq profili ----
            document.add(pdf.section(L(lang, "Sog'liq profili", "Профиль здоровья", "Health profile")));
            if (!health.filled()) {
                document.add(new Paragraph(L(lang, "Profil to'ldirilmagan.", "Профиль не заполнен.", "The profile is not filled in."), pdf.small));
            } else {
                PdfPTable h = pdf.infoTable();
                if (health.bloodGroup() != null) {
                    pdf.infoRow(h, L(lang, "Qon guruhi", "Группа крови", "Blood group"), blood(health));
                }
                if (health.heightCm() != null) pdf.infoRow(h, L(lang, "Bo'yi", "Рост", "Height"), health.heightCm() + " cm");
                if (health.weightKg() != null) pdf.infoRow(h, L(lang, "Vazni", "Вес", "Weight"), plain(health.weightKg()) + " kg");
                // Allergiya birinchi bo'lib ko'zga tashlansin: boshqa shifokor uchun eng muhim ma'lumot
                if (health.allergies() != null) {
                    pdf.infoRow(h, L(lang, "Allergiya", "Аллергия", "Allergies"), health.allergies());
                }
                if (health.chronicConditions() != null) {
                    pdf.infoRow(h, L(lang, "Surunkali kasalliklar", "Хронические заболевания", "Chronic conditions"), health.chronicConditions());
                }
                if (health.currentMedications() != null) {
                    pdf.infoRow(h, L(lang, "Doimiy dorilar", "Постоянные препараты", "Regular medicines"), health.currentMedications());
                }
                if (health.notes() != null) pdf.infoRow(h, L(lang, "Izoh", "Примечание", "Notes"), health.notes());
                document.add(h);
            }

            // ---- Tashriflar ----
            document.add(pdf.section(L(lang, "Tashriflar", "Визиты", "Visits") + " (" + records.size() + ")"));
            if (records.isEmpty()) {
                document.add(new Paragraph(L(lang, "Bu davrda tashriflar yo'q.", "За этот период визитов нет.", "No visits in this period."), pdf.small));
            }
            for (RecordResponse r : records) {
                Paragraph visit = new Paragraph(r.visitAt().format(PdfKit.DATE) + " — " + r.doctorName() + ", "
                        + NotificationTexts.specialty(r.specialtyName(), lang), pdf.textBold);
                visit.setSpacingBefore(8);
                visit.setSpacingAfter(2);
                document.add(visit);
                PdfPTable t = pdf.infoTable();
                if (r.serviceName() != null) pdf.infoRow(t, L(lang, "Xizmat", "Услуга", "Service"), r.serviceName());
                if (r.complaints() != null) pdf.infoRow(t, L(lang, "Shikoyatlar", "Жалобы", "Complaints"), r.complaints());
                if (r.diagnosis() != null) {
                    pdf.infoRow(t, L(lang, "Tashxis", "Диагноз", "Diagnosis"), r.icd10Code() == null ? r.diagnosis()
                            : r.diagnosis() + L(lang, " (XKT-10: ", " (МКБ-10: ", " (ICD-10: ") + r.icd10Code() + ")");
                }
                if (!r.items().isEmpty()) {
                    StringBuilder drugs = new StringBuilder();
                    for (RecordResponse.Item i : r.items()) {
                        if (!drugs.isEmpty()) drugs.append('\n');
                        drugs.append("• ").append(i.drugName());
                        for (String part : new String[]{i.dosage(), i.howOften(lang), i.howLong(lang)}) {
                            if (part != null && !part.isBlank()) drugs.append(", ").append(part);
                        }
                    }
                    pdf.infoRow(t, L(lang, "Retsept", "Рецепт", "Prescription"), drugs.toString());
                }
                if (r.recommendations() != null) {
                    pdf.infoRow(t, L(lang, "Tavsiyalar", "Рекомендации", "Advice"), r.recommendations());
                }
                document.add(t);
            }

            // ---- Tahlil ko'rsatkichlari ----
            if (!values.isEmpty()) {
                document.add(pdf.section(L(lang, "Tahlil ko'rsatkichlari", "Показатели анализов", "Lab values")));
                PdfPTable t = pdf.table(new float[]{1.3f, 2.6f, 1.6f, 1.8f, 0.9f},
                        L(lang, "Sana", "Дата", "Date"), L(lang, "Ko'rsatkich", "Показатель", "Test"),
                        L(lang, "Natija", "Результат", "Result"), L(lang, "Me'yor", "Норма", "Reference"), "");
                for (LabValueDtos.Response v : values) {
                    boolean abnormal = v.flag() == LabFlag.LOW || v.flag() == LabFlag.HIGH;
                    t.addCell(pdf.cell(v.measuredAt() == null ? "-" : v.measuredAt().format(PdfKit.DATE), pdf.text));
                    t.addCell(pdf.cell(v.name(), pdf.text));
                    String result = v.value() != null ? plain(v.value()) : v.textValue();
                    t.addCell(pdf.cell(result == null ? "-" : result + (v.unit() == null ? "" : " " + v.unit()),
                            abnormal ? pdf.danger : pdf.text));
                    t.addCell(pdf.cell(reference(v), pdf.text));
                    t.addCell(pdf.cell(v.flag() == LabFlag.HIGH ? "↑" : v.flag() == LabFlag.LOW ? "↓" : "", pdf.danger));
                }
                document.add(t);
            }

            // ---- Dorilar ----
            if (!medications.isEmpty()) {
                document.add(pdf.section(L(lang, "Dori qabul qilish rejasi", "План приёма лекарств", "Medication plan")));
                PdfPTable t = pdf.table(new float[]{2.4f, 1.6f, 1.6f, 2.2f},
                        L(lang, "Dori", "Препарат", "Medicine"), L(lang, "Doza", "Доза", "Dose"),
                        L(lang, "Vaqtlari", "Время", "Times"), L(lang, "Muddat", "Срок", "Period"));
                for (MedicationResponse m : medications) {
                    t.addCell(pdf.cell(m.drugName(), m.active() ? pdf.textBold : pdf.text));
                    t.addCell(pdf.cell(m.dosage(), pdf.text));
                    t.addCell(pdf.cell(String.join(", ", m.times()), pdf.text));
                    t.addCell(pdf.cell(m.startDate().format(PdfKit.DATE) + " – " + m.endDate().format(PdfKit.DATE), pdf.text));
                }
                document.add(t);
            }

            // ---- Ma'lumotnomalar ----
            if (!certificates.isEmpty()) {
                document.add(pdf.section(L(lang, "Ma'lumotnomalar", "Справки", "Certificates")));
                PdfPTable t = pdf.table(new float[]{1.4f, 3.2f, 2.2f},
                        "№", L(lang, "Hujjat", "Документ", "Document"), L(lang, "Berilgan", "Выдана", "Issued"));
                for (CertificateDtos.Response c : certificates) {
                    t.addCell(pdf.cell(c.number(), pdf.text));
                    t.addCell(pdf.cell(c.title() + (c.revoked() ? L(lang, " (bekor qilingan)", " (аннулирована)", " (revoked)") : ""),
                            c.revoked() ? pdf.small : pdf.text));
                    t.addCell(pdf.cell(c.issuedAt().format(PdfKit.DATE) + ", " + c.doctorName(), pdf.text));
                }
                document.add(t);
            }

            // ---- Fayllar ro'yxati ----
            if (!files.isEmpty()) {
                document.add(pdf.section(L(lang, "Yuklangan tahlil fayllari", "Загруженные файлы анализов", "Uploaded lab files")));
                for (LabResultResponse f : files) {
                    document.add(new Paragraph("• " + f.createdAt().format(PdfKit.DATE) + " — " + f.title()
                            + " (" + f.fileName() + ")", pdf.text));
                }
                document.add(new Paragraph(attachments
                        ? L(lang, "PDF va rasm fayllar ushbu hujjat oxirida ilova qilingan.",
                        "PDF-файлы и изображения приложены в конце документа.",
                        "PDF files and images are attached at the end of this document.")
                        : L(lang, "Fayllarning o'zi kiritilmagan: ularni saytdagi \"Tahlil natijalari\" bo'limidan yuklab olish mumkin.",
                        "Сами файлы не включены: их можно скачать на сайте в разделе «Результаты анализов».",
                        "The files themselves are not included: download them on the site under \"Lab results\"."), pdf.small));
            }

            Paragraph footer = new Paragraph(L(lang,
                    "Ko'chirma BaxaMed tizimida bemor so'rovi bilan avtomatik tuzildi. Davolash bo'yicha qarorlarni shifokor bilan maslahatlashib qabul qiling.",
                    "Выписка автоматически сформирована в системе BaxaMed по запросу пациента. Решения о лечении принимайте вместе с врачом.",
                    "This summary was generated automatically by BaxaMed at the patient's request. Make treatment decisions together with a doctor."),
                    pdf.small);
            footer.setSpacingBefore(18);
            document.add(footer);

            document.close();
            return out.toByteArray();
        } catch (Exception e) {
            throw new IllegalStateException("PDF hujjatni yaratib bo'lmadi", e);
        }
    }

    private static String period(String lang, LocalDate from, LocalDate to) {
        if (from == null && to == null) return L(lang, "Barcha vaqt", "За всё время", "All time");
        return (from == null ? "…" : from.format(PdfKit.DATE)) + " – " + (to == null ? "…" : to.format(PdfKit.DATE));
    }

    private static String blood(HealthDtos.Response h) {
        String group = switch (h.bloodGroup()) {
            case "O" -> "O (I)";
            case "A" -> "A (II)";
            case "B" -> "B (III)";
            case "AB" -> "AB (IV)";
            default -> h.bloodGroup();
        };
        return h.rh() == null ? group : group + ("POSITIVE".equals(h.rh()) ? " Rh+" : " Rh−");
    }

    private static String reference(LabValueDtos.Response v) {
        if (v.refMin() == null && v.refMax() == null) return "-";
        if (v.refMin() == null) return "≤ " + plain(v.refMax());
        if (v.refMax() == null) return "≥ " + plain(v.refMin());
        return plain(v.refMin()) + " – " + plain(v.refMax());
    }

    private static String plain(BigDecimal value) {
        return value.stripTrailingZeros().toPlainString();
    }

    private static String L(String lang, String uzText, String ruText, String enText) {
        return I18n.pick(lang, uzText, ruText, enText);
    }
}
