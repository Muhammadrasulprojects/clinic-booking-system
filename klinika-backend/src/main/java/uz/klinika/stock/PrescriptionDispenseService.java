package uz.klinika.stock;

import uz.klinika.common.World;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import uz.klinika.appointment.Appointment;
import uz.klinika.appointment.AppointmentRepository;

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
 * Retsept bo'yicha dori berish: shifokor retseptni saqlaganda ombordagi dorilar avtomatik beriladi,
 * yetmaganlari "berish navbati"da (pending) turadi.
 */
@Service
@RequiredArgsConstructor
public class PrescriptionDispenseService {

    private final PrescribedStockRepository prescribedRepository;
    private final World world;
    private final StockMovementRepository movementRepository;
    private final StockItemRepository itemRepository;
    private final StockBatchRepository batchRepository;
    private final AppointmentRepository appointmentRepository;
    private final StockLedger ledger;
    private final Clock clock;

    /** Shifokor retseptni saqlaganda, ombordagi dorilar avtomatik beriladi (yetarli bo'lsa). */
    @Value("${app.stock.auto-dispense:true}")
    private boolean autoDispense;

    /** Retsept saqlanganda chaqiriladi. Yetmaydigan qatorlar tegilmay, "berish navbati"da qoladi. */
    @Transactional
    public void autoDispense(Long staffId, Long appointmentId) {
        // Demo shifokor retsepti haqiqiy ombordan dori kamaytirmaydi
        if (autoDispense && !world.demo()) {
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
            BigDecimal remaining = StockMapper.scale(e.getValue().subtract(done.getOrDefault(e.getKey(), BigDecimal.ZERO)));
            if (remaining.signum() <= 0) {
                continue;
            }
            StockItem item = itemRepository.lockById(e.getKey()).orElse(null);
            if (item == null || !item.isActive() || ledger.availableOf(item).compareTo(remaining) < 0) {
                continue;
            }
            ledger.take(item, remaining, "Retsept bo'yicha", appointmentId, staffId);
        }
        movementRepository.flush();
        return pendingOf(prescribedRepository.needsFor(appointmentId)).stream().findFirst().orElse(null);
    }

    /** Berilishi kerak, lekin hali berilmagan dorilar (oxirgi 7 kun qabullari). */
    @Transactional(readOnly = true)
    public List<StockResponses.Pending> pending() {
        return pendingOf(prescribedRepository.needsSince(LocalDateTime.now(clock).minusDays(7), world.demo()));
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
            BigDecimal needed = StockMapper.scale((BigDecimal) r[2]);
            BigDecimal given = StockMapper.scale(done.getOrDefault(aid + ":" + item.getId(), BigDecimal.ZERO));
            BigDecimal remaining = needed.subtract(given);
            if (remaining.signum() <= 0) {
                continue;
            }
            BigDecimal available = StockMapper.scale(availableByItem.getOrDefault(item.getId(), BigDecimal.ZERO));
            byAppointment.computeIfAbsent(aid, k -> new ArrayList<>()).add(new StockResponses.PendingLine(
                    item.getId(), item.getName(), item.getUnit(), needed, given, remaining, available,
                    available.compareTo(remaining) >= 0, item.getPrice(),
                    item.getPrice() == null ? null : item.getPrice().multiply(remaining).setScale(2, RoundingMode.HALF_UP)));
        }
        List<StockResponses.Pending> result = new ArrayList<>();
        for (Appointment a : appointmentRepository.findAllById(byAppointment.keySet())) {
            result.add(new StockResponses.Pending(a.getId(), a.getPersonName(),
                    a.getDoctor().getUser().getFullName(), a.getStartAt(), byAppointment.get(a.getId())));
        }
        result.sort(Comparator.comparing(StockResponses.Pending::visitAt));
        return result;
    }
}
