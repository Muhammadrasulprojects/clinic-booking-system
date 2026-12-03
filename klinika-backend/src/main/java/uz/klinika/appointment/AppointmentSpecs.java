package uz.klinika.appointment;

import jakarta.persistence.criteria.JoinType;
import org.springframework.data.jpa.domain.Specification;

import java.time.LocalDate;
import java.util.Locale;

/** Admin uchun qabullarni filtrlash shartlari. */
public final class AppointmentSpecs {

    private AppointmentSpecs() {
    }

    /** Haqiqiy yoki demo dunyo qabullari (bemor bo'yicha, World). */
    public static Specification<Appointment> inWorld(boolean demo) {
        return (root, query, cb) -> cb.equal(root.get("patient").get("demo"), demo);
    }

    public static Specification<Appointment> onDate(LocalDate date) {
        return (root, query, cb) -> date == null ? null : cb.and(
                cb.greaterThanOrEqualTo(root.get("startAt"), date.atStartOfDay()),
                cb.lessThan(root.get("startAt"), date.plusDays(1).atStartOfDay()));
    }

    public static Specification<Appointment> forDoctor(Long doctorId) {
        return (root, query, cb) -> doctorId == null ? null
                : cb.equal(root.get("doctor").get("id"), doctorId);
    }

    public static Specification<Appointment> withStatus(AppointmentStatus status) {
        return (root, query, cb) -> status == null ? null : cb.equal(root.get("status"), status);
    }

    /** Kunlar oralig'i (ikkalasi ham kiradi); null chegara cheklamaydi. */
    public static Specification<Appointment> between(LocalDate from, LocalDate to) {
        return (root, query, cb) -> {
            if (from == null && to == null) return null;
            if (from == null) return cb.lessThan(root.get("startAt"), to.plusDays(1).atStartOfDay());
            if (to == null) return cb.greaterThanOrEqualTo(root.get("startAt"), from.atStartOfDay());
            return cb.and(cb.greaterThanOrEqualTo(root.get("startAt"), from.atStartOfDay()),
                    cb.lessThan(root.get("startAt"), to.plusDays(1).atStartOfDay()));
        };
    }

    /** Bemor yoki oila a'zosi ismi bo'yicha (katta-kichik harf farqsiz). */
    public static Specification<Appointment> personLike(String text) {
        return (root, query, cb) -> {
            if (text == null || text.isBlank()) return null;
            String pattern = "%" + text.trim().toLowerCase(Locale.ROOT)
                    .replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%";
            var member = root.join("familyMember", JoinType.LEFT);
            return cb.or(cb.like(cb.lower(root.get("patient").get("fullName")), pattern, '\\'),
                    cb.like(cb.lower(member.get("fullName")), pattern, '\\'));
        };
    }
}
