package uz.klinika.stock;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public final class StockResponses {

    private StockResponses() {
    }

    /**
     * total: barcha partiyalardagi qoldiq. available: ishlatsa bo'ladigani (muddati o'tmagan).
     * low: faol mahsulot va available minimal miqdordan oshmasa.
     */
    /** price: sotish narxi (1 birlik); stockCost: qoldiqning kirim narxi bo'yicha qiymati (narxi bor partiyalar). */
    public record Item(Long id, String name, StockKind kind, String unit, BigDecimal minQuantity, boolean active,
                       BigDecimal total, BigDecimal available, LocalDate nearestExpiry, boolean low, BigDecimal price,
                       BigDecimal stockCost) {
    }

    public record Batch(Long id, Long itemId, String itemName, String unit, String batchNo, LocalDate expiresOn,
                        BigDecimal quantityIn, BigDecimal quantityLeft, String supplier, LocalDateTime receivedAt,
                        boolean expired, boolean expiringSoon, BigDecimal unitCost) {
    }

    /** low: zaxirasi kam mahsulotlar. expiring: muddati o'tgan yoki 30 kun ichida o'tadigan partiyalar. */
    public record Alerts(List<Item> low, List<Batch> expiring) {
    }

    public record Movement(Long id, String itemName, String unit, MovementType type, BigDecimal quantity,
                           String reason, Long appointmentId, String createdByName, LocalDateTime createdAt) {
    }

    /** Bitta qabul bo'yicha berilishi kerak bo'lgan dorilar. */
    /** price: 1 birlik narxi; amount: berilishi kerak bo'lgan qoldiq summasi (narx bo'lmasa null). */
    public record PendingLine(Long itemId, String name, String unit, BigDecimal needed, BigDecimal dispensed,
                              BigDecimal remaining, BigDecimal available, boolean enough, BigDecimal price,
                              BigDecimal amount) {
    }

    public record Pending(Long appointmentId, String patientName, String doctorName, LocalDateTime visitAt,
                          List<PendingLine> lines) {
    }

    /** Buyurtma tavsiyasi: suggested = maqsadli zaxira − mavjud. consumed30 — oxirgi 30 kunda sarflangan. */
    public record Reorder(Long itemId, String name, String unit, BigDecimal available, BigDecimal minQuantity,
                          BigDecimal consumed30, BigDecimal suggested) {
    }
}
