package uz.klinika.review;

import java.time.LocalDateTime;

/** Ochiq ko'rinish: muallifning to'liq ismi emas, "Sardor A." shaklida. */
public record ReviewResponse(Long id, int rating, String comment, String authorName, LocalDateTime createdAt) {

    public static ReviewResponse from(Review r) {
        return new ReviewResponse(r.getId(), r.getRating(), r.getComment(),
                maskName(r.getPatient().getFullName()), r.getCreatedAt());
    }

    static String maskName(String fullName) {
        String[] parts = fullName.trim().split("\\s+");
        if (parts.length < 2) return parts[0];
        return parts[0] + " " + parts[1].charAt(0) + ".";
    }
}
