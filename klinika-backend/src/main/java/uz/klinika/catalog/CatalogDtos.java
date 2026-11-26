package uz.klinika.catalog;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.List;

public final class CatalogDtos {

    private CatalogDtos() {
    }

    /** doctorIds: yaratishda darhol ulanadigan shifokorlar (bo'sh bo'lishi mumkin). */
    public record CreateRequest(
            @NotBlank(message = "Nomi kiritilmagan") @Size(max = 150) String name,
            @NotNull @Min(value = 5, message = "Kamida 5 daqiqa") @Max(value = 480, message = "Ko'pi bilan 480 daqiqa")
            Integer durationMinutes,
            @NotNull(message = "Narx kiritilmagan") @DecimalMin(value = "0", message = "Narx manfiy bo'lmasin")
            BigDecimal price,
            List<Long> doctorIds
    ) {
    }

    /** applyPrice: yangi narxni ulangan hamma shifokorlarga ham qo'yish (aks holda faqat yangi ulanganlarga). */
    public record UpdateRequest(
            @NotBlank(message = "Nomi kiritilmagan") @Size(max = 150) String name,
            @NotNull @Min(value = 5, message = "Kamida 5 daqiqa") @Max(value = 480, message = "Ko'pi bilan 480 daqiqa")
            Integer durationMinutes,
            @NotNull(message = "Narx kiritilmagan") @DecimalMin(value = "0", message = "Narx manfiy bo'lmasin")
            BigDecimal price,
            boolean applyPrice
    ) {
    }

    /** Xizmatni ko'rsatadigan shifokorlar (to'liq ro'yxat): qo'shilganlar ulanadi, chiqarilganlar yashiriladi. */
    public record DoctorsRequest(@NotNull List<Long> doctorIds) {
    }

    /** serviceId: shu shifokordagi yozuv (narx va ish haqi foizi shunda). */
    public record DoctorLink(Long serviceId, Long doctorId, String doctorName, String specialty, BigDecimal price,
                             int durationMinutes, boolean active) {
    }

    public record Entry(Long id, String name, int durationMinutes, BigDecimal price, boolean active,
                        List<DoctorLink> doctors) {
    }
}
