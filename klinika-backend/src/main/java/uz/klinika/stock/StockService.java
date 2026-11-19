package uz.klinika.stock;

import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import uz.klinika.audit.AuditAction;
import uz.klinika.appointment.Appointment;
import uz.klinika.appointment.AppointmentRepository;
import uz.klinika.audit.AuditService;
import uz.klinika.common.BadRequestException;
import uz.klinika.common.ConflictException;
import uz.klinika.common.NotFoundException;
import uz.klinika.user.UserRepository;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Ombor. Qoldiq faqat partiyalarda turadi; har bir o'zgarish stock_movements'ga yoziladi.
 * Berish (dispense) muddati yaqin partiyadan boshlanadi (FEFO), muddati o'tgan partiyadan berilmaydi.
 */
@Service
@RequiredArgsConstructor
public class StockService {

    private static final int EXPIRY_WARN_DAYS = 30;

    private final StockItemRepository itemRepository;
    private final StockBatchRepository batchRepository;
    private final StockMovementRepository movementRepository;
    private final UserRepository userRepository;
    private final PrescribedStockRepository prescribedRepository;
    private final AppointmentRepository appointmentRepository;
    private final AuditService auditService;
    private final Clock clock;

    /** Shifokor retseptni saqlaganda, ombordagi dorilar avtomatik beriladi (yetarli bo'lsa). */
    @Value("${app.stock.auto-dispense:true}")
    private boolean autoDispense;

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
        if (req.active() != null) {
            item.setActive(req.active());
        }
        itemRepository.save(item);
        auditService.log(AuditAction.STOCK_ITEM_SAVED, "stock_item", item.getId(), item.getName());
        return toItem(item, batchesOf(item.getId()));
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
                .map(i -> toItem(i, byItem.getOrDefault(i.getId(), List.of()), today))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<StockResponses.Batch> batches(Long itemId) {
        LocalDate today = LocalDate.now(clock);
        return batchRepository.findByItem(itemId).stream().map(b -> toBatch(b, today)).toList();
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
                .map(i -> toItem(i, byItem.getOrDefault(i.getId(), List.of()), today))
                .filter(StockResponses.Item::low)
                .sorted(Comparator.comparing(StockResponses.Item::available))
                .toList();
        List<StockResponses.Batch> expiring = inStock.stream()
                .map(b -> toBatch(b, today))
                .filter(b -> b.expired() || b.expiringSoon())
                .sorted(Comparator.comparing(StockResponses.Batch::expiresOn))
                .toList();
        return new StockResponses.Alerts(low, expiring);
    }

    @Transactional(readOnly = true)
    public List<StockResponses.Movement> movements(Long itemId, int limit) {
        var page = PageRequest.of(0, Math.min(Math.max(limit, 1), 200));
        var list = itemId == null ? movementRepository.findRecent(page) : movementRepository.findByItem(itemId, page);
        return list.stream().map(StockService::toMovement).toList();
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
        BigDecimal qty = scale(req.quantity());
        StockBatch b = new StockBatch();
        b.setItem(item);
        b.setBatchNo(blankToNull(req.batchNo()));
        b.setExpiresOn(req.expiresOn());
        b.setQuantityIn(qty);
        b.setQuantityLeft(qty);
        b.setSupplier(blankToNull(req.supplier()));
        b.setReceivedAt(LocalDateTime.now(clock));
        b.setReceivedBy(staffId);
        batchRepository.save(b);
        move(item, b, MovementType.RECEIPT, qty, req.supplier(), null, staffId);
        auditService.log(AuditAction.STOCK_RECEIVED, "stock_item", item.getId(), item.getName() + " +" + qty);
        return toItem(item, batchesOf(itemId));
    }

    /** Bemorga berish / sarflash. Bir nechta partiyaga bo'linishi mumkin. */
    @Transactional
    public StockResponses.Item dispense(Long staffId, StockRequests.DispenseRequest req) {
        StockItem item = itemRepository.lockById(req.itemId()).orElseThrow(() -> new NotFoundException("Mahsulot topilmadi"));
        BigDecimal need = scale(req.quantity());
        BigDecimal available = availableOf(item);
        if (available.compareTo(need) < 0) {
            throw new BadRequestException("Omborda yetarli emas. Mavjud: " + available.stripTrailingZeros().toPlainString()
                    + " " + item.getUnit());
        }
        take(item, need, req.note(), req.appointmentId(), staffId);
        return toItem(item, batchesOf(item.getId()));
    }

    private BigDecimal availableOf(StockItem item) {
        return batchRepository.findUsable(item.getId(), LocalDate.now(clock)).stream()
                .map(StockBatch::getQuantityLeft).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    /** FEFO: avval muddati yaqin partiyadan. Yetarliligi chaqiruvchi tomonidan tekshirilgan bo'lishi shart. */
    private void take(StockItem item, BigDecimal need, String note, Long appointmentId, Long staffId) {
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

    // ---------- Avtomatlashtirish ----------

    public boolean itemExists(Long id) {
        return itemRepository.existsById(id);
    }

    /** Retsept saqlanganda chaqiriladi. Yetmaydigan qatorlar tegilmay, "berish navbati"da qoladi. */
    @Transactional
    public void autoDispense(Long staffId, Long appointmentId) {
        if (autoDispense) {
            dispenseAppointment(staffId, appointmentId);
        }
    }

    /**
     * Qabul retseptidagi ombor dorilarini beradi: kerak − allaqachon berilgan. Takror chaqirish xavfsiz.
     * Bir qator bo'yicha yetarli bo'lmasa, o'sha qator o'tkazib yuboriladi (xato tashlanmaydi).
     */
    @Transactional
    public StockResponses.Pending dispenseAppointment(Long staffId, Long appointmentId) {
        Map<Long, BigDecimal> needs = new LinkedHashMap<>();
        for (Object[] r : prescribedRepository.needsFor(appointmentId)) {
            needs.put((Long) r[1], (BigDecimal) r[2]);
        }
        if (needs.isEmpty()) {
            return null;
        }
        Map<Long, BigDecimal> done = new HashMap<>();
        for (Object[] r : movementRepository.dispensedFor(List.of(appointmentId))) {
            done.put((Long) r[1], (BigDecimal) r[2]);
        }
        for (Map.Entry<Long, BigDecimal> e : needs.entrySet()) {
            BigDecimal remaining = scale(e.getValue().subtract(done.getOrDefault(e.getKey(), BigDecimal.ZERO)));
            if (remaining.signum() <= 0) {
                continue;
            }
            StockItem item = itemRepository.lockById(e.getKey()).orElse(null);
            if (item == null || !item.isActive() || availableOf(item).compareTo(remaining) < 0) {
                continue;
            }
            take(item, remaining, "Retsept bo'yicha", appointmentId, staffId);
        }
        movementRepository.flush();
        return pendingOf(prescribedRepository.needsFor(appointmentId)).stream().findFirst().orElse(null);
    }

    /** Berilishi kerak, lekin hali berilmagan dorilar (oxirgi 7 kun qabullari). */
    @Transactional(readOnly = true)
    public List<StockResponses.Pending> pending() {
        return pendingOf(prescribedRepository.needsSince(LocalDateTime.now(clock).minusDays(7)));
    }

    private List<StockResponses.Pending> pendingOf(List<Object[]> needRows) {
        if (needRows.isEmpty()) {
            return List.of();
        }
        List<Long> appointmentIds = needRows.stream().map(r -> (Long) r[0]).distinct().toList();
        Map<String, BigDecimal> done = new HashMap<>();
        for (Object[] r : movementRepository.dispensedFor(appointmentIds)) {
            done.put(r[0] + ":" + r[1], (BigDecimal) r[2]);
        }
        LocalDate today = LocalDate.now(clock);
        Map<Long, BigDecimal> availableByItem = new HashMap<>();
        for (StockBatch b : batchRepository.findAllInStock()) {
            if (!b.isExpired(today)) {
                availableByItem.merge(b.getItem().getId(), b.getQuantityLeft(), BigDecimal::add);
            }
        }
        Map<Long, StockItem> items = new HashMap<>();
        itemRepository.findAllById(needRows.stream().map(r -> (Long) r[1]).distinct().toList())
                .forEach(i -> items.put(i.getId(), i));
        Map<Long, List<StockResponses.PendingLine>> byAppointment = new LinkedHashMap<>();
        for (Object[] r : needRows) {
            Long aid = (Long) r[0];
            StockItem item = items.get((Long) r[1]);
            if (item == null) {
                continue;
            }
            BigDecimal needed = scale((BigDecimal) r[2]);
            BigDecimal given = scale(done.getOrDefault(aid + ":" + item.getId(), BigDecimal.ZERO));
            BigDecimal remaining = needed.subtract(given);
            if (remaining.signum() <= 0) {
                continue;
            }
            BigDecimal available = scale(availableByItem.getOrDefault(item.getId(), BigDecimal.ZERO));
            byAppointment.computeIfAbsent(aid, k -> new ArrayList<>()).add(new StockResponses.PendingLine(
                    item.getId(), item.getName(), item.getUnit(), needed, given, remaining, available,
                    available.compareTo(remaining) >= 0));
        }
        List<StockResponses.Pending> result = new ArrayList<>();
        for (Appointment a : appointmentRepository.findAllById(byAppointment.keySet())) {
            result.add(new StockResponses.Pending(a.getId(), a.getPersonName(),
                    a.getDoctor().getUser().getFullName(), a.getStartAt(), byAppointment.get(a.getId())));
        }
        result.sort(Comparator.comparing(StockResponses.Pending::visitAt));
        return result;
    }

    /** Zaxirasi kam mahsulotlar uchun buyurtma tavsiyasi: maqsad = max(2 × minimal, 30 kunlik sarf). */
    @Transactional(readOnly = true)
    public List<StockResponses.Reorder> reorder() {
        Map<Long, BigDecimal> consumed = new HashMap<>();
        for (Object[] r : movementRepository.consumptionSince(LocalDateTime.now(clock).minusDays(30))) {
            consumed.put((Long) r[0], (BigDecimal) r[1]);
        }
        return alerts().low().stream().map(i -> {
            BigDecimal used = scale(consumed.getOrDefault(i.id(), BigDecimal.ZERO));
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
            move(b.getItem(), b, MovementType.WRITE_OFF, qty.negate(), "Muddati o'tgan (avtomatik)", null, null);
            count++;
        }
        return count;
    }

    /** Muddati o'tgan yoki singan partiyani hisobdan chiqarish. */
    @Transactional
    public StockResponses.Batch writeOff(Long staffId, Long batchId, StockRequests.WriteOffRequest req) {
        StockBatch b = batchRepository.lockById(batchId).orElseThrow(() -> new NotFoundException("Partiya topilmadi"));
        BigDecimal qty = scale(req.quantity());
        if (qty.compareTo(b.getQuantityLeft()) > 0) {
            throw new BadRequestException("Partiyada faqat " + b.getQuantityLeft().stripTrailingZeros().toPlainString() + " qolgan");
        }
        b.setQuantityLeft(b.getQuantityLeft().subtract(qty));
        move(b.getItem(), b, MovementType.WRITE_OFF, qty.negate(), req.reason(), null, staffId);
        auditService.log(AuditAction.STOCK_WRITTEN_OFF, "stock_batch", b.getId(),
                b.getItem().getName() + " -" + qty + " (" + req.reason() + ")");
        return toBatch(b, LocalDate.now(clock));
    }

    /** Inventarizatsiya: partiyaning haqiqiy qoldig'ini kiritish. */
    @Transactional
    public StockResponses.Batch adjust(Long staffId, Long batchId, StockRequests.AdjustRequest req) {
        StockBatch b = batchRepository.lockById(batchId).orElseThrow(() -> new NotFoundException("Partiya topilmadi"));
        BigDecimal target = scale(req.quantityLeft());
        if (target.compareTo(b.getQuantityIn()) > 0) {
            throw new BadRequestException("Qoldiq kirim miqdoridan oshmasin (" + b.getQuantityIn().stripTrailingZeros().toPlainString() + ")");
        }
        BigDecimal diff = target.subtract(b.getQuantityLeft());
        if (diff.signum() == 0) {
            throw new BadRequestException("Qoldiq o'zgarmadi");
        }
        b.setQuantityLeft(target);
        move(b.getItem(), b, MovementType.ADJUST, diff, req.reason(), null, staffId);
        auditService.log(AuditAction.STOCK_ADJUSTED, "stock_batch", b.getId(),
                b.getItem().getName() + " " + (diff.signum() > 0 ? "+" : "") + diff + " (" + req.reason() + ")");
        return toBatch(b, LocalDate.now(clock));
    }

    // ---------- Yordamchilar ----------

    private void move(StockItem item, StockBatch batch, MovementType type, BigDecimal qty, String reason,
                      Long appointmentId, Long staffId) {
        StockMovement m = new StockMovement();
        m.setItem(item);
        m.setBatch(batch);
        m.setType(type);
        m.setQuantity(qty);
        m.setReason(truncate(reason, 200));
        m.setAppointmentId(appointmentId);
        m.setCreatedBy(staffId);
        m.setCreatedByName(staffId == null ? "Tizim" : userRepository.findById(staffId).map(u -> u.getFullName()).orElse("—"));
        m.setCreatedAt(LocalDateTime.now(clock));
        movementRepository.save(m);
    }

    private List<StockBatch> batchesOf(Long itemId) {
        return batchRepository.findByItem(itemId).stream().filter(b -> b.getQuantityLeft().signum() > 0).toList();
    }

    private StockResponses.Item toItem(StockItem i, List<StockBatch> batches) {
        return toItem(i, batches, LocalDate.now(clock));
    }

    private static StockResponses.Item toItem(StockItem i, List<StockBatch> batches, LocalDate today) {
        BigDecimal total = BigDecimal.ZERO.setScale(2);
        BigDecimal available = BigDecimal.ZERO.setScale(2);
        LocalDate nearest = null;
        for (StockBatch b : batches) {
            total = total.add(b.getQuantityLeft());
            if (!b.isExpired(today)) {
                available = available.add(b.getQuantityLeft());
                if (b.getExpiresOn() != null && (nearest == null || b.getExpiresOn().isBefore(nearest))) {
                    nearest = b.getExpiresOn();
                }
            }
        }
        boolean low = i.isActive() && i.getMinQuantity().signum() > 0 && available.compareTo(i.getMinQuantity()) <= 0;
        return new StockResponses.Item(i.getId(), i.getName(), i.getKind(), i.getUnit(), i.getMinQuantity(), i.isActive(),
                total, available, nearest, low);
    }

    private static StockResponses.Batch toBatch(StockBatch b, LocalDate today) {
        boolean expired = b.isExpired(today);
        boolean soon = !expired && b.getExpiresOn() != null && !b.getExpiresOn().isAfter(today.plusDays(EXPIRY_WARN_DAYS));
        return new StockResponses.Batch(b.getId(), b.getItem().getId(), b.getItem().getName(), b.getItem().getUnit(),
                b.getBatchNo(), b.getExpiresOn(), b.getQuantityIn(), b.getQuantityLeft(), b.getSupplier(),
                b.getReceivedAt(), expired, soon);
    }

    private static StockResponses.Movement toMovement(StockMovement m) {
        return new StockResponses.Movement(m.getId(), m.getItem().getName(), m.getItem().getUnit(), m.getType(),
                m.getQuantity(), m.getReason(), m.getAppointmentId(), m.getCreatedByName(), m.getCreatedAt());
    }

    private static BigDecimal scale(BigDecimal v) {
        return v.setScale(2, RoundingMode.HALF_UP);
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }

    private static String truncate(String s, int max) {
        if (s == null || s.isBlank()) {
            return null;
        }
        return s.length() > max ? s.substring(0, max) : s.trim();
    }
}
