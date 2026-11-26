package uz.klinika.report;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import static uz.klinika.common.I18n.pick;

/** Rahbar hisobotidagi oddiy tildagi xulosalar (uz/ru/en). Faqat tayyor raqamlardan ishlaydi, bazaga murojaat qilmaydi. */
final class ReportInsights {

    private static final String[] WEEKDAYS = {"", "Dushanba", "Seshanba", "Chorshanba", "Payshanba", "Juma", "Shanba", "Yakshanba"};

    private ReportInsights() {
    }

    static List<String> insights(ReportMetrics.Core now, ReportMetrics.Core before, BigDecimal debt, List<ManagementReport.DoctorRow> doctors,
                                 List<ManagementReport.HeatCell> heatmap, ManagementReport.Money money,
                                 ManagementReport.Marketing marketing, ManagementReport.Crm crm, String l) {
        List<String> out = new ArrayList<>();
        Double cash = change(now.cashIn(), before.cashIn());
        if (cash != null && Math.abs(cash) >= 1) {
            long p = Math.abs(Math.round(cash));
            boolean up = cash > 0;
            String total = sum(now.cashIn(), l);
            out.add(pick(l,
                    "Kassa tushumi o'tgan davrga nisbatan " + p + "% " + (up ? "oshdi" : "kamaydi") + " (" + total + ").",
                    "Кассовая выручка " + (up ? "выросла" : "снизилась") + " на " + p + "% к прошлому периоду (" + total + ").",
                    "Cash revenue " + (up ? "rose" : "fell") + " " + p + "% versus the previous period (" + total + ")."));
        } else if (now.cashIn().signum() > 0) {
            String total = sum(now.cashIn(), l);
            out.add(pick(l, "Kassa tushumi: " + total + ", o'tgan davr bilan deyarli bir xil.",
                    "Кассовая выручка: " + total + ", почти как в прошлом периоде.",
                    "Cash revenue: " + total + ", about the same as the previous period."));
        }
        Double fresh = change(now.newPatients(), before.newPatients());
        if (fresh != null && Math.abs(fresh) >= 10) {
            long p = Math.abs(Math.round(fresh));
            boolean up = fresh > 0;
            String n = now.newPatients().toPlainString();
            out.add(pick(l, "Yangi bemorlar " + p + "% " + (up ? "ko'paydi" : "kamaydi") + " (" + n + " kishi).",
                    "Новых пациентов " + (up ? "стало больше" : "стало меньше") + " на " + p + "% (" + n + " чел.).",
                    "New patients " + (up ? "increased" : "decreased") + " by " + p + "% (" + n + ")."));
        }
        doctors.stream().filter(d -> d.revenue().signum() > 0).findFirst().ifPresent(d -> out.add(pick(l,
                "Eng ko'p tushum: " + d.name() + " (" + sum(d.revenue(), l) + ", " + d.completed() + " ta qabul).",
                "Больше всего выручки: " + d.name() + " (" + sum(d.revenue(), l) + ", приёмов: " + d.completed() + ").",
                "Top revenue: " + d.name() + " (" + sum(d.revenue(), l) + ", " + d.completed() + " appointments).")));
        doctors.stream()
                .filter(d -> d.visits() >= 5 && d.noShowPercent() >= 15)
                .max(Comparator.comparingDouble(ManagementReport.DoctorRow::noShowPercent))
                .ifPresent(d -> {
                    long p = Math.round(d.noShowPercent());
                    out.add(pick(l,
                            d.name() + " bemorlarining " + p + "% i kelmayapti: eslatmalar va oldindan tasdiqlashni kuchaytirish kerak.",
                            "У врача " + d.name() + " не приходят " + p + "% пациентов: стоит усилить напоминания и предварительное подтверждение.",
                            p + "% of " + d.name() + "'s patients do not show up: strengthen reminders and advance confirmation."));
                });
        heatmap.stream().max(Comparator.comparingLong(ManagementReport.HeatCell::visits)).ifPresent(h -> {
            String at = weekday(h.weekday(), l) + " " + String.format("%02d:00", h.hour());
            out.add(pick(l,
                    "Eng band vaqt: " + at + " (" + h.visits() + " ta qabul). Shu vaqtga qo'shimcha shifokor yoki registrator qo'yish mumkin.",
                    "Самое загруженное время: " + at + " (приёмов: " + h.visits() + "). На это время можно поставить дополнительного врача или регистратора.",
                    "Busiest time: " + at + " (" + h.visits() + " appointments). Consider adding a doctor or receptionist at this time."));
        });
        if (now.returningPercent().compareTo(BigDecimal.valueOf(30)) < 0 && now.visits().signum() > 0) {
            String p = now.returningPercent().toPlainString();
            out.add(pick(l,
                    "Qaytib keladigan bemorlar kam (" + p + "%). CRM'dagi \"Uzoq kelmaganlar\" va \"Qayta qabul\" ro'yxatlari bilan ishlash foydali.",
                    "Мало возвращающихся пациентов (" + p + "%). Полезно работать со списками CRM «Давно не приходили» и «Повторный приём».",
                    "Few patients come back (" + p + "%). Working through the CRM \"Lapsed patients\" and \"Follow-up\" lists will help."));
        }
        if (debt.signum() > 0) {
            String d = sum(debt, l);
            out.add(pick(l,
                    "Bemorlar qarzi: " + d + ". Registratura \"Mijozlar, Qarzdorlar\" ro'yxati bilan ishlashi kerak.",
                    "Долги пациентов: " + d + ". Регистратуре стоит поработать со списком «Клиенты, Должники».",
                    "Patient debt: " + d + ". Reception should work through the \"Patients, Debtors\" list."));
        }
        if (money.cashIn().signum() > 0 && money.promoDiscounts().multiply(BigDecimal.TEN).compareTo(money.cashIn()) > 0) {
            String d = sum(money.promoDiscounts(), l);
            out.add(pick(l,
                    "Promo-kod chegirmalari tushumning 10% idan oshdi (" + d + "). Kodlar shartlarini tekshirib chiqing.",
                    "Скидки по промокодам превысили 10% выручки (" + d + "). Проверьте условия кодов.",
                    "Promo code discounts exceeded 10% of revenue (" + d + "). Review the code conditions."));
        }
        if (marketing.packagesSold() > 0) {
            long n = marketing.packagesSold();
            String a = sum(marketing.packagesAmount(), l);
            long used = marketing.packageServicesUsed();
            out.add(pick(l,
                    n + " ta paket sotildi (" + a + "), " + used + " ta xizmat paketdan ishlatildi.",
                    "Продано пакетов: " + n + " (" + a + "), использовано услуг из пакетов: " + used + ".",
                    n + " packages sold (" + a + "), " + used + " package services used."));
        }
        if (crm.patientsContacted() > 0) {
            long c = crm.patientsContacted();
            long b = crm.bookedAfter();
            long p = Math.round(crm.conversionPercent());
            out.add(pick(l,
                    "CRM: " + c + " bemor bilan bog'lanildi, ulardan " + b + " tasi 14 kun ichida qabulga yozildi (" + p + "%).",
                    "CRM: связались с " + c + " пациентами, из них " + b + " записались в течение 14 дней (" + p + "%).",
                    "CRM: " + c + " patients contacted, " + b + " of them booked within 14 days (" + p + "%)."));
        }
        if (out.isEmpty()) {
            out.add(pick(l, "Bu davrda ma'lumot kam. Davrni kengaytirib ko'ring.",
                    "За этот период мало данных. Попробуйте расширить период.",
                    "There is little data for this period. Try a longer period."));
        }
        return out;
    }

    private static String weekday(int isoDay, String l) {
        String[] ru = {"", "Понедельник", "Вторник", "Среда", "Четверг", "Пятница", "Суббота", "Воскресенье"};
        String[] en = {"", "Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday"};
        return pick(l, WEEKDAYS[isoDay], ru[isoDay], en[isoDay]);
    }

    static Double change(BigDecimal now, BigDecimal before) {
        if (now == null || before == null || before.signum() == 0) return null;
        return now.subtract(before).multiply(BigDecimal.valueOf(100))
                .divide(before.abs(), 1, RoundingMode.HALF_UP).doubleValue();
    }

    static String sum(BigDecimal v, String l) {
        return sum(v).replace(" so'm", pick(l, " so'm", " сум", " UZS"));
    }

    /** 1234567.00 -> "1 234 567 so'm" */
    static String sum(BigDecimal v) {
        String digits = v.setScale(0, RoundingMode.HALF_UP).abs().toPlainString();
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < digits.length(); i++) {
            if (i > 0 && (digits.length() - i) % 3 == 0) sb.append(' ');
            sb.append(digits.charAt(i));
        }
        return (v.signum() < 0 ? "-" : "") + sb + " so'm";
    }
}
