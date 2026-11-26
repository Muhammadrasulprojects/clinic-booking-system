package uz.klinika.stock;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.List;

/** Ombor entity'larini javob DTO'lariga aylantirish va kichik yordamchilar (holatsiz). */
final class StockMapper {

    /** Shu kundan kam qolgan partiya "muddati yaqin" deb belgilanadi. */
    static final int EXPIRY_WARN_DAYS = 30;

    private StockMapper() {
    }

    static StockResponses.Item toItem(StockItem i, List<StockBatch> batches, LocalDate today) {
        BigDecimal total = BigDecimal.ZERO.setScale(2);
        BigDecimal available = BigDecimal.ZERO.setScale(2);
        LocalDate nearest = null;
        BigDecimal stockCost = null;
        for (StockBatch b : batches) {
            total = total.add(b.getQuantityLeft());
            if (b.getUnitCost() != null) {
                BigDecimal cost = b.getUnitCost().multiply(b.getQuantityLeft());
                stockCost = (stockCost == null ? BigDecimal.ZERO : stockCost).add(cost);
            }
            if (!b.isExpired(today)) {
                available = available.add(b.getQuantityLeft());
                if (b.getExpiresOn() != null && (nearest == null || b.getExpiresOn().isBefore(nearest))) {
                    nearest = b.getExpiresOn();
                }
            }
        }
        boolean low = i.isActive() && i.getMinQuantity().signum() > 0 && available.compareTo(i.getMinQuantity()) <= 0;
        return new StockResponses.Item(i.getId(), i.getName(), i.getKind(), i.getUnit(), i.getMinQuantity(), i.isActive(),
                total, available, nearest, low, i.getPrice(),
                stockCost == null ? null : stockCost.setScale(2, RoundingMode.HALF_UP));
    }

    static StockResponses.Batch toBatch(StockBatch b, LocalDate today) {
        boolean expired = b.isExpired(today);
        boolean soon = !expired && b.getExpiresOn() != null && !b.getExpiresOn().isAfter(today.plusDays(EXPIRY_WARN_DAYS));
        return new StockResponses.Batch(b.getId(), b.getItem().getId(), b.getItem().getName(), b.getItem().getUnit(),
                b.getBatchNo(), b.getExpiresOn(), b.getQuantityIn(), b.getQuantityLeft(), b.getSupplier(),
                b.getReceivedAt(), expired, soon, b.getUnitCost());
    }

    static StockResponses.Movement toMovement(StockMovement m) {
        return new StockResponses.Movement(m.getId(), m.getItem().getName(), m.getItem().getUnit(), m.getType(),
                m.getQuantity(), m.getReason(), m.getAppointmentId(), m.getCreatedByName(), m.getCreatedAt());
    }

    static BigDecimal scale(BigDecimal v) {
        return v.setScale(2, RoundingMode.HALF_UP);
    }

    static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }

    static String truncate(String s, int max) {
        if (s == null || s.isBlank()) {
            return null;
        }
        return s.length() > max ? s.substring(0, max) : s.trim();
    }
}
