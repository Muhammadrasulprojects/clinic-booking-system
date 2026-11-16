package uz.klinika.timeoff;

import java.time.LocalDate;

/** Ochiq profil uchun: faqat sanalar, sababi ko'rsatilmaydi. */
public record DateRange(LocalDate startDate, LocalDate endDate) {

    public static DateRange from(TimeOff t) {
        return new DateRange(t.getStartDate(), t.getEndDate());
    }
}
