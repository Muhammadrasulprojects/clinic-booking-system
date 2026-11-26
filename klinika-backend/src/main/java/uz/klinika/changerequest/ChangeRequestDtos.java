package uz.klinika.changerequest;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import uz.klinika.schedule.WorkingHoursDto;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public final class ChangeRequestDtos {

    private ChangeRequestDtos() {
    }

    /** affected: ta'til so'rovi uchun, shu kunlarga yozilgan faol qabullar soni (tasdiqlashda e'tiborga olish uchun). */
    public record Response(Long id, Long doctorId, String doctorName, RequestType type, RequestStatus status,
                           List<WorkingHoursDto> days, List<WorkingHoursDto> currentDays, LocalDate startDate,
                           LocalDate endDate, String reason, int affected, String decidedByName,
                           LocalDateTime decidedAt, String decisionNote, LocalDateTime createdAt) {
    }

    public record Decision(boolean cancelExisting, @Size(max = 300) String note) {
    }

    public record Rejection(@NotBlank(message = "Rad etish sababini yozing") @Size(max = 300) String note) {
    }

    public record Count(long pending) {
    }
}
