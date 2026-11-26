package uz.klinika.billing;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import uz.klinika.audit.AuditAction;
import uz.klinika.audit.AuditService;
import uz.klinika.common.BadRequestException;
import uz.klinika.common.ConflictException;
import uz.klinika.common.ForbiddenException;
import uz.klinika.common.NotFoundException;
import uz.klinika.user.Role;
import uz.klinika.user.UserRepository;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Kassa smenalari: ochish, yopish (naqd pulni sanab solishtirish) va hisobot. */
@Service
@RequiredArgsConstructor
public class ShiftService {

    private static final BigDecimal ZERO = BigDecimal.ZERO.setScale(2);

    private final CashShiftRepository shiftRepository;
    private final PaymentRepository paymentRepository;
    private final UserRepository userRepository;
    private final AuditService auditService;
    private final JdbcTemplate jdbc;
    private final Clock clock;

    /** To'lov qabul qilishdan oldin chaqiriladi. */
    @Transactional(readOnly = true)
    public CashShift requireOpen(Long cashierId) {
        return shiftRepository.findOpen(cashierId)
                .orElseThrow(() -> new BadRequestException("Avval kassa smenasini oching"));
    }

    @Transactional
    public ShiftResponse open(Long cashierId, ShiftRequests.Open req) {
        if (shiftRepository.findOpen(cashierId).isPresent()) {
            throw new ConflictException("Sizda ochiq smena allaqachon bor");
        }
        CashShift s = new CashShift();
        s.setCashierId(cashierId);
        s.setCashierName(userRepository.findById(cashierId)
                .orElseThrow(() -> new NotFoundException("Foydalanuvchi topilmadi")).getFullName());
        s.setOpenedAt(LocalDateTime.now(clock));
        s.setOpeningCash(req.openingCash().setScale(2, RoundingMode.HALF_UP));
        s.setStatus(ShiftStatus.OPEN);
        shiftRepository.saveAndFlush(s);
        auditService.log(AuditAction.SHIFT_OPENED, "cash_shift", s.getId(), "boshlang'ich naqd " + s.getOpeningCash());
        return toResponse(s);
    }

    @Transactional(readOnly = true)
    public Optional<ShiftResponse> current(Long cashierId) {
        return shiftRepository.findOpen(cashierId).map(this::toResponse);
    }

    /** Smenani egasi yoki admin yopadi. */
    @Transactional
    public ShiftResponse close(Long staffId, Role role, Long shiftId, ShiftRequests.Close req) {
        CashShift s = shiftRepository.lockById(shiftId).orElseThrow(() -> new NotFoundException("Smena topilmadi"));
        if (!s.getCashierId().equals(staffId) && role != Role.ADMIN) {
            throw new ForbiddenException("Smenani faqat egasi yoki admin yopa oladi");
        }
        if (s.getStatus() == ShiftStatus.CLOSED) {
            throw new BadRequestException("Smena allaqachon yopilgan");
        }
        ShiftResponse live = toResponse(s);
        s.setExpectedCash(live.expectedCash());
        s.setCountedCash(req.countedCash().setScale(2, RoundingMode.HALF_UP));
        s.setNote(req.note() == null || req.note().isBlank() ? null : req.note().trim());
        s.setClosedAt(LocalDateTime.now(clock));
        s.setStatus(ShiftStatus.CLOSED);
        ShiftResponse closed = toResponse(s);
        auditService.log(AuditAction.SHIFT_CLOSED, "cash_shift", s.getId(),
                "kutilgan " + s.getExpectedCash() + ", sanalgan " + s.getCountedCash() + ", farq " + closed.difference());
        return closed;
    }

    /** [from, to] kunlarda ochilgan smenalar (admin va registrator ko'radi). */
    @Transactional(readOnly = true)
    public List<ShiftResponse> list(LocalDate from, LocalDate to) {
        LocalDate end = to == null ? LocalDate.now(clock) : to;
        LocalDate start = from == null ? end.minusDays(6) : from;
        if (start.isAfter(end) || start.plusDays(92).isBefore(end)) {
            throw new BadRequestException("Davr noto'g'ri yoki 3 oydan uzun");
        }
        return shiftRepository.findOpenedBetween(start.atStartOfDay(), end.plusDays(1).atStartOfDay()).stream()
                .map(this::toResponse).toList();
    }

    private ShiftResponse toResponse(CashShift s) {
        Map<PaymentMethod, BigDecimal> byMethod = new EnumMap<>(PaymentMethod.class);
        for (PaymentMethod m : PaymentMethod.values()) {
            byMethod.put(m, ZERO);
        }
        long count = 0;
        BigDecimal total = ZERO;
        if (s.getId() != null) {
            for (Object[] row : paymentRepository.totalsByMethod(s.getId())) {
                BigDecimal sum = ((BigDecimal) row[1]).setScale(2, RoundingMode.HALF_UP);
                byMethod.put((PaymentMethod) row[0], sum);
                total = total.add(sum);
                count += (Long) row[2];
            }
        }
        BigDecimal refunds = s.getId() == null ? ZERO : paymentRepository.refundsOfShift(s.getId()).setScale(2, RoundingMode.HALF_UP);
        if (s.getId() != null) {
            // Paket sotuvlari (va qaytarishlari) ham smena kassasiga kiradi
            for (Map<String, Object> row : jdbc.queryForList(
                    "SELECT method, COALESCE(SUM(amount), 0) AS total, COUNT(*) AS cnt FROM package_payments WHERE shift_id = ? GROUP BY method", s.getId())) {
                PaymentMethod m = PaymentMethod.valueOf((String) row.get("method"));
                BigDecimal sum = ((BigDecimal) row.get("total")).setScale(2, RoundingMode.HALF_UP);
                byMethod.put(m, byMethod.get(m).add(sum));
                total = total.add(sum);
                count += ((Number) row.get("cnt")).longValue();
            }
            refunds = refunds.add(jdbc.queryForObject(
                    "SELECT COALESCE(SUM(amount), 0) FROM package_payments WHERE shift_id = ? AND amount < 0", BigDecimal.class, s.getId()).setScale(2, RoundingMode.HALF_UP));
        }
        BigDecimal expected = s.getStatus() == ShiftStatus.CLOSED && s.getExpectedCash() != null
                ? s.getExpectedCash()
                : s.getOpeningCash().add(byMethod.get(PaymentMethod.CASH));
        BigDecimal difference = s.getCountedCash() == null ? null : s.getCountedCash().subtract(expected);
        return new ShiftResponse(s.getId(), s.getCashierName(), s.getStatus(), s.getOpenedAt(), s.getClosedAt(),
                s.getOpeningCash(), expected, s.getCountedCash(), difference, s.getNote(), byMethod, total, refunds, count);
    }
}
