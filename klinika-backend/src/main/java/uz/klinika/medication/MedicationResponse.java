package uz.klinika.medication;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

/**
 * Dori ichish jadvali. 16.10: takenToday — bugun "ichdim" deb belgilangan vaqtlar (masalan ["08:00"]),
 * takenTotal / dueTotal — boshidan hozirgacha nechta doza belgilangani va nechtasi vaqti kelgani.
 */
public record MedicationResponse(Long id, String drugName, String dosage, List<String> times, LocalDate startDate,
                                 LocalDate endDate, boolean enabled, String personName, boolean active,
                                 List<String> takenToday, int takenTotal, int dueTotal) {

    public static MedicationResponse from(MedicationPlan p, LocalDate today) {
        return from(p, today, List.of(), 0, 0);
    }

    public static MedicationResponse from(MedicationPlan p, LocalDate today, List<String> takenToday, int takenTotal,
                                          int dueTotal) {
        return new MedicationResponse(p.getId(), p.getDrugName(), p.getDosage(),
                p.timeList().stream().map(LocalTime::toString).toList(),
                p.getStartDate(), p.getEndDate(), p.isEnabled(),
                p.getFamilyMember() != null ? p.getFamilyMember().getFullName() : p.getPatient().getFullName(),
                !today.isAfter(p.getEndDate()), takenToday, takenTotal, dueTotal);
    }
}
