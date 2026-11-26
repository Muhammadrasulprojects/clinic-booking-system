package uz.klinika.stock;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;

public final class StockRequests {

    private StockRequests() {
    }

    public record ItemRequest(
            @NotBlank(message = "Nomi kiritilmagan") @Size(max = 150) String name,
            @NotNull StockKind kind,
            @NotBlank(message = "O'lchov birligi kiritilmagan") @Size(max = 20) String unit,
            @NotNull @DecimalMin("0") BigDecimal minQuantity,
            Boolean active,
            @DecimalMin(value = "0", message = "Narx manfiy bo'lmasin") BigDecimal price
    ) {
        public ItemRequest(String name, StockKind kind, String unit, BigDecimal minQuantity, Boolean active) {
            this(name, kind, unit, minQuantity, active, null);
        }
    }

    public record ReceiptRequest(
            @NotNull @DecimalMin(value = "0.01", message = "Miqdor 0 dan katta bo'lsin") BigDecimal quantity,
            @Size(max = 60) String batchNo,
            LocalDate expiresOn,
            @Size(max = 150) String supplier,
            @DecimalMin(value = "0", message = "Narx manfiy bo'lmasin") BigDecimal unitCost
    ) {
        public ReceiptRequest(BigDecimal quantity, String batchNo, LocalDate expiresOn, String supplier) {
            this(quantity, batchNo, expiresOn, supplier, null);
        }
    }

    public record DispenseRequest(
            @NotNull Long itemId,
            @NotNull @DecimalMin(value = "0.01", message = "Miqdor 0 dan katta bo'lsin") BigDecimal quantity,
            Long appointmentId,
            @Size(max = 200) String note
    ) {
    }

    public record WriteOffRequest(
            @NotNull @DecimalMin(value = "0.01", message = "Miqdor 0 dan katta bo'lsin") BigDecimal quantity,
            @NotBlank(message = "Sababni yozing") @Size(max = 200) String reason
    ) {
    }

    public record AdjustRequest(
            @NotNull @DecimalMin(value = "0", message = "Qoldiq manfiy bo'lmasin") BigDecimal quantityLeft,
            @NotBlank(message = "Sababni yozing") @Size(max = 200) String reason
    ) {
    }
}
