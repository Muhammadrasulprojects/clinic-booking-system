package uz.klinika.stats;

import uz.klinika.common.World;
import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import uz.klinika.appointment.AppointmentStatus;
import uz.klinika.common.BadRequestException;
import uz.klinika.review.RatingSummary;
import uz.klinika.review.ReviewService;
import uz.klinika.user.Role;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Admin dashboard uchun hisobotlar. Hamma hisob bazada (GROUP BY, COUNT, SUM) bajariladi:
 * qabullar Java'ga yuklanib sanalmaydi, shuning uchun ma'lumot ko'paysa ham tez ishlaydi.
 * Sana appointment.start_at bo'yicha olinadi (qabul qaysi kunga belgilangan bo'lsa).
 */
@Service
@RequiredArgsConstructor
public class StatsService {

    private static final int MAX_RANGE_DAYS = 366;
    private static final int TOP_DOCTORS = 5;
    private static final String CANCELLED = "uz.klinika.appointment.AppointmentStatus.CANCELLED";

    private final EntityManager em;
    private final World world;
    private final ReviewService reviewService;
    private final Clock clock;

    @Transactional(readOnly = true)
    public StatsResponse compute(LocalDate fromParam, LocalDate toParam) {
        world.enterReports();
        LocalDate to = toParam != null ? toParam : LocalDate.now(clock);
        LocalDate from = fromParam != null ? fromParam : to.minusDays(29);
        if (to.isBefore(from)) throw new BadRequestException("'to' sanasi 'from' dan oldin bo'lishi mumkin emas");
        if (ChronoUnit.DAYS.between(from, to) >= MAX_RANGE_DAYS) throw new BadRequestException("Davr 1 yildan oshmasin");

        LocalDateTime start = from.atStartOfDay();
        LocalDateTime end = to.plusDays(1).atStartOfDay();

        // 1. Holatlar bo'yicha soni
        Map<AppointmentStatus, Long> counts = new EnumMap<>(AppointmentStatus.class);
        for (AppointmentStatus s : AppointmentStatus.values()) counts.put(s, 0L);
        em.createQuery("""
                        select a.status, count(a) from Appointment a
                        where a.startAt >= :start and a.startAt < :end
                        group by a.status""", Object[].class)
                .setParameter("start", start).setParameter("end", end)
                .getResultList()
                .forEach(r -> counts.put((AppointmentStatus) r[0], num(r[1])));

        long total = counts.values().stream().mapToLong(Long::longValue).sum();
        long cancelled = counts.get(AppointmentStatus.CANCELLED);
        long completed = counts.get(AppointmentStatus.COMPLETED);
        long noShow = counts.get(AppointmentStatus.NO_SHOW);

        Map<String, Long> byStatus = new LinkedHashMap<>();
        counts.forEach((k, v) -> byStatus.put(k.name(), v));

        // 2. Kunlik qabullar (bekor qilinganlarsiz). Natijada yo'q kunlar 0 bilan to'ldiriladi.
        Map<LocalDate, Long> perDay = new HashMap<>();
        @SuppressWarnings("unchecked")
        List<Object[]> dailyRows = em.createNativeQuery("""
                        select cast(start_at as date) as day, count(*) from appointments
                        where start_at >= :start and start_at < :end and status <> 'CANCELLED'
                        group by 1""")
                .setParameter("start", start).setParameter("end", end)
                .getResultList();
        dailyRows.forEach(r -> perDay.put(toLocalDate(r[0]), num(r[1])));
        List<StatsResponse.DailyCount> daily = new ArrayList<>();
        for (LocalDate d = from; !d.isAfter(to); d = d.plusDays(1)) {
            daily.add(new StatsResponse.DailyCount(d, perDay.getOrDefault(d, 0L)));
        }

        // 3. Eng band shifokorlar
        List<Object[]> doctorRows = em.createQuery("""
                        select d.id, u.fullName, s.name, count(a),
                               sum(case when a.status = uz.klinika.appointment.AppointmentStatus.COMPLETED then 1 else 0 end)
                        from Appointment a join a.doctor d join d.user u join d.specialty s
                        where a.startAt >= :start and a.startAt < :end and a.status <> %s
                        group by d.id, u.fullName, s.name
                        order by count(a) desc""".formatted(CANCELLED), Object[].class)
                .setParameter("start", start).setParameter("end", end)
                .setMaxResults(TOP_DOCTORS)
                .getResultList();
        Map<Long, RatingSummary> ratings = reviewService.summaries(doctorRows.stream().map(r -> (Long) r[0]).toList());
        List<StatsResponse.DoctorStat> topDoctors = doctorRows.stream().map(r -> {
            RatingSummary rating = ratings.get((Long) r[0]);
            return new StatsResponse.DoctorStat((Long) r[0], (String) r[1], (String) r[2], num(r[3]), num(r[4]),
                    rating == null ? null : rating.average());
        }).toList();

        // 4. Mutaxassisliklar bo'yicha
        List<StatsResponse.SpecialtyStat> bySpecialty = em.createQuery("""
                        select s.name, count(a)
                        from Appointment a join a.doctor d join d.specialty s
                        where a.startAt >= :start and a.startAt < :end and a.status <> %s
                        group by s.name
                        order by count(a) desc""".formatted(CANCELLED), Object[].class)
                .setParameter("start", start).setParameter("end", end)
                .getResultList().stream()
                .map(r -> new StatsResponse.SpecialtyStat((String) r[0], num(r[1])))
                .toList();

        // 5. Shu davrda ro'yxatdan o'tgan bemorlar
        long newPatients = em.createQuery("""
                        select count(u) from User u
                        where u.role = :role and u.createdAt >= :start and u.createdAt < :end""", Long.class)
                .setParameter("role", Role.PATIENT).setParameter("start", start).setParameter("end", end)
                .getSingleResult();

        // 6. Tushum: o'tkazilgan qabullarning (yozilgan paytdagi) narxlari yig'indisi
        BigDecimal revenueSum = em.createQuery("""
                        select sum(a.price) from Appointment a
                        where a.startAt >= :start and a.startAt < :end
                          and a.status = uz.klinika.appointment.AppointmentStatus.COMPLETED""", BigDecimal.class)
                .setParameter("start", start).setParameter("end", end)
                .getSingleResult();
        BigDecimal revenue = revenueSum == null ? BigDecimal.ZERO : revenueSum;

        return new StatsResponse(from, to, total, byStatus,
                percent(cancelled, total),
                percent(noShow, completed + noShow),
                newPatients, revenue, daily, topDoctors, bySpecialty);
    }

    private static long num(Object o) {
        return o == null ? 0 : ((Number) o).longValue();
    }

    private static double percent(long part, long whole) {
        return whole == 0 ? 0 : Math.round(part * 1000.0 / whole) / 10.0;
    }

    private static LocalDate toLocalDate(Object o) {
        if (o instanceof LocalDate d) return d;
        if (o instanceof java.sql.Date d) return d.toLocalDate();
        return LocalDate.parse(o.toString());
    }
}
