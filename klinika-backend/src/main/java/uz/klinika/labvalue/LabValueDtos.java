package uz.klinika.labvalue;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public final class LabValueDtos {

    private LabValueDtos() {
    }

    public record Row(
            @NotBlank(message = "Ko'rsatkich nomi kiritilmagan") @Size(max = 100) String name,
            BigDecimal value,
            @Size(max = 100) String textValue,
            @Size(max = 30) String unit,
            BigDecimal refMin,
            BigDecimal refMax
    ) {
    }

    public record SaveRequest(
            @NotEmpty(message = "Kamida bitta ko'rsatkich kiriting") @Size(max = 60) List<@Valid @NotNull Row> values,
            boolean finish
    ) {
    }

    public record Response(Long id, Long orderId, Long appointmentId, Long familyMemberId, String personName,
                           String name, BigDecimal value, String textValue, String unit, BigDecimal refMin,
                           BigDecimal refMax, LabFlag flag, LocalDateTime measuredAt) {
    }
}
