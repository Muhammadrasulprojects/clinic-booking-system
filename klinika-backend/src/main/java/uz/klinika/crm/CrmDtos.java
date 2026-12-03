package uz.klinika.crm;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Map;

public final class CrmDtos {

    private CrmDtos() {
    }

    /**
     * detail: ro'yxatdagi sabab (so'rov tilida, masalan "Oxirgi qabul 200 kun oldin"). lastContact*: oxirgi aloqa.
     * done: shu ro'yxat bo'yicha ish bajarilgan (natija yozilgan) — faqat "ishlanganlar ham" so'ralganda keladi.
     */
    public record Row(Long patientId, String name, String phone, boolean telegram, String detail, LocalDate lastVisit,
                      int visits, LocalDateTime lastContactAt, String lastContactOutcome, LocalDate nextContactOn,
                      boolean done) {
    }

    public record Summary(Map<String, Integer> counts) {
    }

    public record ContactRequest(
            @NotNull Long patientId,
            @NotNull @Pattern(regexp = "CALL|TELEGRAM|VISIT|NOTE", message = "Aloqa turi noto'g'ri") String channel,
            @NotNull @Pattern(regexp = "REACHED|NO_ANSWER|BOOKED|DECLINED|LATER|NOTE", message = "Natija noto'g'ri") String outcome,
            @Size(max = 20) String reason,
            @Size(max = 500) String note,
            LocalDate nextContactOn
    ) {
    }

    public record Contact(Long id, String channel, String outcome, String reason, String note, LocalDate nextContactOn,
                          String byName, LocalDateTime createdAt) {
    }

    public record MessageRequest(@NotNull Long patientId, @NotBlank(message = "Xabar matnini yozing") @Size(max = 1000) String text,
                                 @Size(max = 20) String reason) {
    }
}
