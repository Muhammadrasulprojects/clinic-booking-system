package uz.klinika.stock;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import uz.klinika.audit.AuditAction;
import uz.klinika.audit.AuditService;
import uz.klinika.common.BadRequestException;
import uz.klinika.common.ConflictException;
import uz.klinika.common.NotFoundException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Ombor. Qoldiq faqat partiyalarda turadi; har bir o'zgarish stock_movements'ga yoziladi.
 * Berish (dispense) muddati yaqin partiyadan boshlanadi (FEFO), muddati o'tgan partiyadan berilmaydi.
 * Qoldiqni o'zgartirish {@link StockLedger}da, retsept bo'yicha berish {@link PrescriptionDispenseService}da.
 */
@Service
@RequiredArgsConstructor
public class StockService {

    private final StockItemRepository itemRepository;
    private final StockBatchRepository batchRepository;
    private final StockMovementRepository movementRepository;
    private final StockLedger ledger;
    private final AuditService auditService;
    private final Clock clock;

    // ---------- Katalog ----------

    @Transactional
    public StockResponses.Item saveItem(Long id, StockRequests.ItemRequest req) {
        String name = req.name().trim();
        itemRepository.findByExactName(name).ifPresent(other -> {
            if (!other.getId().equals(id)) {
                throw new ConflictException("Bunday nomli mahsulot allaqachon bor");
            }
        });
        StockItem item = id == null ? new StockItem()
                : itemRepository.findById(id).orElseThrow(() -> new NotFoundException("Mahsulot topilmadi"));
        item.setName(name);
        item.setKind(req.kind());
        item.setUnit(req.unit().trim());
        item.setMinQuantity(req.minQuantity().setScale(2, RoundingMode.HALF_UP));
        item.setPrice(req.price() == null ? null : req.price().setScale(2, RoundingMode.HALF_UP));
        if (req.active() != null) {
            item.setActive(req.active());
        }
        itemRepository.save(item);
        auditService.log(AuditAction.STOCK_ITEM_SAVED, "stock_item", item.getId(), item.getName());
        return toItem(item, ledger.batchesOf(item.getId()));
    }

    @Transactional(readOnly = true)
    public List<StockResponses.Item> items(boolean onlyActive) {
        LocalDate today = LocalDate.now(clock);
        Map<Long, List<StockBatch>> byItem = new HashMap<>();
        for (StockBatch b : batchRepository.findAllInStock()) {
            byItem.computeIfAbsent(b.getItem().getId(), k -> new ArrayList<>()).add(b);
        }
        return itemRepository.findAll().stream()
                .filter(i -> !onlyActive || i.isActive())
                .sorted(Comparator.comparing(i -> i.getName().toLowerCase()))
                .map(i -> StockMapper.toItem(i, byItem.getOrDefault(i.getId(), List.of()), today))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<StockResponses.Batch> batches(Long itemId) {
        LocalDate today = LocalDate.now(clock);
        return batchRepository.findByItem(itemId).stream().map(b -> StockMapper.toBatch(b, today)).toList();
    }

    @Transactional(readOnly = true)
    public StockResponses.Alerts alerts() {
        LocalDate today = LocalDate.now(clock);
        List<StockBatch> inStock = batchRepository.findAllInStock();
        Map<Long, List<StockBatch>> byItem = new HashMap<>();
        for (StockBatch b : inStock) {
            byItem.computeIfAbsent(b.getItem().getId(), k -> new ArrayList<>()).add(b);
        }
        List<StockResponses.Item> low = itemRepository.findAll().stream()
                .filter(StockItem::isActive)
                .map(i -> StockMapper.toItem(i, byItem.getOrDefault(i.getId(), List.of()), today))
                .filter(StockResponses.Item::low)
                .sorted(Comparator.comparing(StockResponses.Item::available))
                .toList();
        List<StockResponses.Batch> expiring = inStock.stream()
                .map(b -> StockMapper.toBatch(b, today))
                .filter(b -> b.expired() || b.expiringSoon())
                .sorted(Comparator.comparing(StockResponses.Batch::expiresOn))
                .toList();
        return new StockResponses.Alerts(low, expiring);
    }

    @Transactional(readOnly = true)
    public List<StockResponses.Movement> movements(Long itemId, int limit) {
        var page = PageRequest.of(0, Math.min(Math.max(limit, 1), 200));
        var list = itemId == null ? movementRepository.findRecent(page) : movementRepository.findByItem(itemId, page);
        return list.stream().map(StockMapper::toMovement).toList();
    }

    // ---------- Harakatlar ----------

    @Transactional
    public StockResponses.Item receive(Long staffId, Long itemId, StockRequests.ReceiptRequest req) {
        StockItem item = itemRepository.lockById(itemId).orElseThrow(() -> new NotFoundException("Mahsulot topilmadi"));
        if (!item.isActive()) {
            throw new BadRequestException("Mahsulot faol emas");
        }
        LocalDate today = LocalDate.now(clock);
        if (req.expiresOn() != null && req.expiresOn().isBefore(today)) {
            throw new BadRequestException("Yaroqlilik muddati o'tib ketgan tovarni qabul qilib bo'lmaydi");
        }
        BigDecimal qty = StockMapper.scale(req.quantity());
        StockBatch b = new StockBatch();
        b.setItem(item);
        b.setBatchNo(StockMapper.blankToNull(req.batchNo()));
        b.setExpiresOn(req.expiresOn());
        b.setQuantityIn(qty);
        b.setQuantityLeft(qty);
        b.setSupplier(StockMapper.blankToNull(req.supplier()));
        b.setUnitCost(req.unitCost() == null ? null : req.unitCost().setScale(2, RoundingMode.HALF_UP));
        b.setReceivedAt(LocalDateTime.now(clock));
        b.setReceivedBy(staffId);
        batchRepository.save(b);
        ledger.move(item, b, MovementType.RECEIPT, qty, req.supplier(), null, staffId);
        auditService.log(AuditAction.STOCK_RECEIVED, "stock_item", item.getId(), item.getName() + " +" + qty);
        return toItem(item, ledger.batchesOf(itemId));
    }

    /** Bemorga berish / sarflash. Bir nechta partiyaga bo'linishi mumkin. */
    @Transactional
    public StockResponses.Item dispense(Long staffId, StockRequests.DispenseRequest req) {
        StockItem item = itemRepository.lockById(req.itemId()).orElseThrow(() -> new NotFoundException("Mahsulot topilmadi"));
        BigDecimal need = StockMapper.scale(req.quantity());
        BigDecimal available = ledger.availableOf(item);
        if (available.compareTo(need) < 0) {
            throw new BadRequestException("Omborda yetarli emas. Mavjud: " + available.stripTrailingZeros().toPlainString()
                    + " " + item.getUnit());
        }
        ledger.take(item, need, req.note(), req.appointmentId(), staffId);
        return toItem(item, ledger.batchesOf(item.getId()));
    }

    // ---------- Avtomatlashtirish ----------

    public boolean itemExists(Long id) {
        return itemRepository.existsById(id);
    }

    /** Zaxirasi kam mahsulotlar uchun buyurtma tavsiyasi: maqsad = max(2 × minimal, 30 kunlik sarf). */
    @Transactional(readOnly = true)
    public List<StockResponses.Reorder> reorder() {
        Map<Long, BigDecimal> consumed = new HashMap<>();
        for (Object[] r : movementRepository.consumptionSince(LocalDateTime.now(clock).minusDays(30))) {
            consumed.put((Long) r[0], (BigDecimal) r[1]);
        }
        return alerts().low().stream().map(i -> {
            BigDecimal used = StockMapper.scale(consumed.getOrDefault(i.id(), BigDecimal.ZERO));
            BigDecimal target = i.minQuantity().multiply(BigDecimal.valueOf(2)).max(used);
            BigDecimal suggested = target.subtract(i.available()).max(i.minQuantity()).setScale(0, RoundingMode.CEILING);
            return new StockResponses.Reorder(i.id(), i.name(), i.unit(), i.available(), i.minQuantity(), used, suggested);
        }).toList();
    }

    /** Kunlik ish: muddati o'tgan partiyalar qoldig'ini avtomatik hisobdan chiqaradi. */
    @Transactional
    public int writeOffExpired() {
        int count = 0;
        for (StockBatch b : batchRepository.findExpiredInStock(LocalDate.now(clock))) {
            BigDecimal qty = b.getQuantityLeft();
            b.setQuantityLeft(BigDecimal.ZERO.setScale(2));
            ledger.move(b.getItem(), b, MovementType.WRITE_OFF, qty.negate(), "Muddati o'tgan (avtomatik)", null, null);
            count++;
        }
        return count;
    }

    /** Muddati o'tgan yoki singan partiyani hisobdan chiqarish. */
    @Transactional
    public StockResponses.Batch writeOff(Long staffId, Long batchId, StockRequests.WriteOffRequest req) {
        StockBatch b = batchRepository.lockById(batchId).orElseThrow(() -> new NotFoundException("Partiya topilmadi"));
        BigDecimal qty = StockMapper.scale(req.quantity());
        if (qty.compareTo(b.getQuantityLeft()) > 0) {
            throw new BadRequestException("Partiyada faqat " + b.getQuantityLeft().stripTrailingZeros().toPlainString() + " qolgan");
        }
        b.setQuantityLeft(b.getQuantityLeft().subtract(qty));
        ledger.move(b.getItem(), b, MovementType.WRITE_OFF, qty.negate(), req.reason(), null, staffId);
        auditService.log(AuditAction.STOCK_WRITTEN_OFF, "stock_batch", b.getId(),
                b.getItem().getName() + " -" + qty + " (" + req.reason() + ")");
        return StockMapper.toBatch(b, LocalDate.now(clock));
    }

    /** Inventarizatsiya: partiyaning haqiqiy qoldig'ini kiritish. */
    @Transactional
    public StockResponses.Batch adjust(Long staffId, Long batchId, StockRequests.AdjustRequest req) {
        StockBatch b = batchRepository.lockById(batchId).orElseThrow(() -> new NotFoundException("Partiya topilmadi"));
        BigDecimal target = StockMapper.scale(req.quantityLeft());
        if (target.compareTo(b.getQuantityIn()) > 0) {
            throw new BadRequestException("Qoldiq kirim miqdoridan oshmasin (" + b.getQuantityIn().stripTrailingZeros().toPlainString() + ")");
        }
        BigDecimal diff = target.subtract(b.getQuantityLeft());
        if (diff.signum() == 0) {
            throw new BadRequestException("Qoldiq o'zgarmadi");
        }
        b.setQuantityLeft(target);
        ledger.move(b.getItem(), b, MovementType.ADJUST, diff, req.reason(), null, staffId);
        auditService.log(AuditAction.STOCK_ADJUSTED, "stock_batch", b.getId(),
                b.getItem().getName() + " " + (diff.signum() > 0 ? "+" : "") + diff + " (" + req.reason() + ")");
        return StockMapper.toBatch(b, LocalDate.now(clock));
    }

    // ---------- Yordamchilar ----------

    private StockResponses.Item toItem(StockItem i, List<StockBatch> batches) {
        return StockMapper.toItem(i, batches, LocalDate.now(clock));
    }
}
