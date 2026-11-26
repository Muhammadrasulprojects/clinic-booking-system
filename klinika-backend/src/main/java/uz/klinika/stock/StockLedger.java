package uz.klinika.stock;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import uz.klinika.audit.AuditAction;
import uz.klinika.audit.AuditService;
import uz.klinika.user.UserRepository;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Ombor qoldig'ini o'zgartiradigan yagona joy: har bir o'zgarish stock_movements'ga yoziladi.
 * Chaqiruvchi tranzaksiya ichida va mahsulotni qulflagan (lockById) bo'lishi kerak.
 */
@Component
@RequiredArgsConstructor
class StockLedger {

    private final StockBatchRepository batchRepository;
    private final StockMovementRepository movementRepository;
    private final UserRepository userRepository;
    private final AuditService auditService;
    private final Clock clock;

    BigDecimal availableOf(StockItem item) {
        return batchRepository.findUsable(item.getId(), LocalDate.now(clock)).stream()
                .map(StockBatch::getQuantityLeft).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    /** FEFO: avval muddati yaqin partiyadan. Yetarliligi chaqiruvchi tomonidan tekshirilgan bo'lishi shart. */
    void take(StockItem item, BigDecimal need, String note, Long appointmentId, Long staffId) {
        BigDecimal rest = need;
        for (StockBatch b : batchRepository.findUsable(item.getId(), LocalDate.now(clock))) {
            if (rest.signum() == 0) {
                break;
            }
            BigDecimal part = b.getQuantityLeft().min(rest);
            b.setQuantityLeft(b.getQuantityLeft().subtract(part));
            move(item, b, MovementType.DISPENSE, part.negate(), note, appointmentId, staffId);
            rest = rest.subtract(part);
        }
        auditService.log(AuditAction.STOCK_DISPENSED, "stock_item", item.getId(), item.getName() + " -" + need);
    }

    void move(StockItem item, StockBatch batch, MovementType type, BigDecimal qty, String reason,
                      Long appointmentId, Long staffId) {
        StockMovement m = new StockMovement();
        m.setItem(item);
        m.setBatch(batch);
        m.setType(type);
        m.setQuantity(qty);
        m.setReason(StockMapper.truncate(reason, 200));
        m.setAppointmentId(appointmentId);
        m.setCreatedBy(staffId);
        m.setCreatedByName(staffId == null ? "Tizim" : userRepository.findById(staffId).map(u -> u.getFullName()).orElse("—"));
        m.setCreatedAt(LocalDateTime.now(clock));
        movementRepository.save(m);
    }

    List<StockBatch> batchesOf(Long itemId) {
        return batchRepository.findByItem(itemId).stream().filter(b -> b.getQuantityLeft().signum() > 0).toList();
    }
}
