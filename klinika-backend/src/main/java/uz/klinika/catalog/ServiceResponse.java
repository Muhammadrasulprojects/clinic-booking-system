package uz.klinika.catalog;

import java.math.BigDecimal;

public record ServiceResponse(Long id, String name, int durationMinutes, BigDecimal price, boolean active) {

    public static ServiceResponse from(MedicalService s) {
        return new ServiceResponse(s.getId(), s.getName(), s.getDurationMinutes(), s.getPrice(), s.isActive());
    }
}
