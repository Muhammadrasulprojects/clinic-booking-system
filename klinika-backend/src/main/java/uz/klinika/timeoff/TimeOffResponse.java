package uz.klinika.timeoff;

import java.time.LocalDate;

public record TimeOffResponse(Long id, LocalDate startDate, LocalDate endDate, String reason) {

    public static TimeOffResponse from(TimeOff t) {
        return new TimeOffResponse(t.getId(), t.getStartDate(), t.getEndDate(), t.getReason());
    }
}
