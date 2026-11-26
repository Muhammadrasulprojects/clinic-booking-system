package uz.klinika.medication;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

public record MedicationResponse(Long id, String drugName, String dosage, List<String> times, LocalDate startDate,
                                 LocalDate endDate, boolean enabled, String personName, boolean active) {

    public static MedicationResponse from(MedicationPlan p, LocalDate today) {
        return new MedicationResponse(p.getId(), p.getDrugName(), p.getDosage(),
                p.timeList().stream().map(LocalTime::toString).toList(),
                p.getStartDate(), p.getEndDate(), p.isEnabled(),
                p.getFamilyMember() != null ? p.getFamilyMember().getFullName() : p.getPatient().getFullName(),
                !today.isAfter(p.getEndDate()));
    }
}
