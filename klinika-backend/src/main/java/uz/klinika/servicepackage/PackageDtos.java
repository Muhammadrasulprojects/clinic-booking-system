package uz.klinika.servicepackage;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import uz.klinika.billing.PaymentMethod;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public final class PackageDtos {

    private PackageDtos() {
    }

    public record ItemRequest(@NotNull Long serviceId, @Min(1) @Max(100) int quantity) {
    }

    public record SaveRequest(
            @NotBlank(message = "Nomi kiritilmagan") @Size(max = 150) String name,
            @Size(max = 500) String description,
            @NotNull @DecimalMin(value = "0.01", message = "Narx 0 dan katta bo'lsin") BigDecimal price,
            @Min(1) @Max(1095) int validDays,
            boolean active,
            @NotEmpty(message = "Paketga kamida bitta xizmat qo'shing") List<@Valid @NotNull ItemRequest> items
    ) {
    }

    public record CatalogItem(Long serviceId, String serviceName, BigDecimal servicePrice, int quantity) {
    }

    /** regularPrice: xizmatlarning alohida narxlari yig'indisi (paket tejamini ko'rsatish uchun). */
    public record Catalog(Long id, String name, String description, BigDecimal price, int validDays, boolean active,
                          BigDecimal regularPrice, List<CatalogItem> items) {
    }

    public record SellRequest(@NotNull Long packageId, @NotNull Long patientId, Long familyMemberId,
                              @NotNull PaymentMethod method) {
    }

    public record OwnedItem(Long id, Long serviceId, String serviceName, int total, int used) {
    }

    /** status: ACTIVE, EXPIRED, USED_UP, REFUNDED. */
    public record Owned(Long id, String name, Long patientId, Long familyMemberId, String personName, BigDecimal price,
                        LocalDateTime purchasedAt, LocalDate expiresOn, String status, int remaining,
                        List<OwnedItem> items) {
    }

    public record RefundResult(Owned pack, BigDecimal refunded) {
    }
}
