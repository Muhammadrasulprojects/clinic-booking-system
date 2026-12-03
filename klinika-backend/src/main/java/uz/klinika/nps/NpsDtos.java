package uz.klinika.nps;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public final class NpsDtos {

    private NpsDtos() {
    }

    public record SubmitRequest(
            @NotNull(message = "Bahoni tanlang") @Min(value = 0, message = "Baho 0 dan 10 gacha") @Max(value = 10, message = "Baho 0 dan 10 gacha") Integer score,
            @Size(max = 1000) String comment
    ) {
    }

    /** Baholanmagan, yaqinda tugagan qabul. */
    /**
     * Shifokorga hali baho qo'yilmagan tugagan qabul. askClinic: shu kartochkada "klinikani tavsiya qilasizmi"
     * savoli ham bo'lsin (bemor hali hech qachon javob bermagan bo'lsa, faqat birinchi kartochkada).
     */
    public record Pending(Long appointmentId, String doctorName, String specialtyName, String serviceName,
                          String personName, LocalDateTime startAt, boolean askClinic) {
    }

    public record DoctorNps(Long doctorId, String doctorName, String specialty, long count, double average,
                            Integer nps) {
    }

    public record Comment(int score, String comment, String doctorName, LocalDateTime createdAt) {
    }

    /**
     * nps: tavsiya qiluvchilar (9–10) ulushi minus tanqidchilar (0–6) ulushi, −100 dan 100 gacha.
     * Javoblar bo'lmasa nps = null. distribution[i] — i bahosini berganlar soni.
     */
    public record Summary(LocalDate from, LocalDate to, long count, double average, Integer nps, long promoters,
                          long passives, long detractors, List<Long> distribution, List<DoctorNps> byDoctor,
                          List<Comment> comments) {
    }
}
