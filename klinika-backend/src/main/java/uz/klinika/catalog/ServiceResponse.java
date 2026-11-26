package uz.klinika.catalog;

import java.math.BigDecimal;

/** catalogId: katalogdagi umumiy xizmat (bir nechta shifokorda bir xil nom). */
public record ServiceResponse(Long id, String name, int durationMinutes, BigDecimal price, boolean active, Long catalogId) {

    public static ServiceResponse from(MedicalService s) {
        return new ServiceResponse(s.getId(), s.getName(), s.getDurationMinutes(), s.getPrice(), s.isActive(),
                s.getCatalogId());
    }
}
