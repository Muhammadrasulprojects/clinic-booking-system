package uz.klinika.doctor;

import org.springframework.data.jpa.domain.Specification;

import java.util.Locale;

/** Shifokorlarni filtrlash uchun dinamik shartlar. null qaytarilsa, shart qo'llanmaydi. */
public final class DoctorSpecs {

    private DoctorSpecs() {
    }

    public static Specification<Doctor> activeOnly(boolean onlyActive) {
        return (root, query, cb) -> onlyActive ? cb.isTrue(root.get("active")) : null;
    }

    /** Haqiqiy yoki demo shifokorlar (World). null: hammasi (admin ro'yxati). */
    public static Specification<Doctor> inWorld(Boolean demo) {
        return (root, query, cb) -> demo == null ? null : cb.equal(root.get("user").get("demo"), demo);
    }

    public static Specification<Doctor> hasSpecialty(Long specialtyId) {
        return (root, query, cb) -> specialtyId == null ? null
                : cb.equal(root.get("specialty").get("id"), specialtyId);
    }

    public static Specification<Doctor> nameContains(String q) {
        return (root, query, cb) -> {
            if (q == null || q.isBlank()) return null;
            String pattern = "%" + q.trim().toLowerCase(Locale.ROOT) + "%";
            return cb.like(cb.lower(root.get("user").get("fullName")), pattern);
        };
    }
}
