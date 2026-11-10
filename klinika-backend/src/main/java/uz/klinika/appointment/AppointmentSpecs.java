package uz.klinika.appointment;

import org.springframework.data.jpa.domain.Specification;

import java.time.LocalDate;

/** Admin uchun qabullarni filtrlash shartlari. */
public final class AppointmentSpecs {

    private AppointmentSpecs() {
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
}
