package uz.klinika.waitlist;

import java.time.LocalDate;
import java.time.LocalDateTime;

public record WaitlistResponse(
        Long id,
        Long doctorId,
        String doctorName,
        String specialtyName,
        LocalDate date,
        LocalDateTime notifiedAt
) {
    public static WaitlistResponse from(WaitlistEntry w) {
        return new WaitlistResponse(w.getId(), w.getDoctor().getId(), w.getDoctor().getUser().getFullName(),
                w.getDoctor().getSpecialty().getName(), w.getWantedDate(), w.getNotifiedAt());
    }
}
