package uz.klinika.report;

import uz.klinika.common.BadRequestException;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;

/** Hisobot davri: [from, to] kunlar (ikkalasi ham kiradi). Bazaga [fromAt, toAt) sifatida beriladi. */
public record Period(LocalDate from, LocalDate to) {

    private static final int MAX_DAYS = 366;

    /** Berilmasa: shu oyning boshidan bugungacha. */
    public static Period of(LocalDate from, LocalDate to, Clock clock) {
        LocalDate today = LocalDate.now(clock);
        LocalDate f = from != null ? from : today.withDayOfMonth(1);
        LocalDate t = to != null ? to : today;
        if (t.isBefore(f)) {
            throw new BadRequestException("Davr boshi oxiridan keyin bo'lmasin");
        }
        if (f.plusDays(MAX_DAYS).isBefore(t)) {
            throw new BadRequestException("Davr bir yildan oshmasin");
        }
        return new Period(f, t);
    }

    public LocalDateTime fromAt() {
        return from.atStartOfDay();
    }

    public LocalDateTime toAt() {
        return to.plusDays(1).atStartOfDay();
    }
}
