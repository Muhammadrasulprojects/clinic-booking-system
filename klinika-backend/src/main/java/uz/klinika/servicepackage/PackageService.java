package uz.klinika.servicepackage;

import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import uz.klinika.appointment.Appointment;
import uz.klinika.audit.AuditAction;
import uz.klinika.audit.AuditService;
import uz.klinika.billing.BillingService;
import uz.klinika.billing.CashShift;
import uz.klinika.billing.Invoice;
import uz.klinika.billing.InvoiceRepository;
import uz.klinika.billing.InvoiceResponse;
import uz.klinika.billing.InvoiceStatus;
import uz.klinika.billing.Payment;
import uz.klinika.billing.PaymentMethod;
import uz.klinika.billing.PaymentRepository;
import uz.klinika.billing.ShiftService;
import uz.klinika.common.BadRequestException;
import uz.klinika.common.ConflictException;
import uz.klinika.common.NotFoundException;
import uz.klinika.user.User;
import uz.klinika.user.UserRepository;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Xizmat paketlari. Sotuv: pul smena kassasiga tushadi (package_payments). Paketdan foydalanish: hisobga PACKAGE usulida
 * to'lov yoziladi, shu paytda tushum tan olinadi va shifokor ulushi (payroll) o'zgarishsiz hisoblanadi.
 */
@Service
@RequiredArgsConstructor
public class PackageService {

    private final JdbcTemplate jdbc;
    private final UserRepository userRepository;
    private final InvoiceRepository invoiceRepository;
    private final PaymentRepository paymentRepository;
    private final ShiftService shiftService;
    private final BillingService billingService;
    private final AuditService auditService;
    private final Clock clock;

    // ---------- Katalog (admin) ----------

    @Transactional(readOnly = true)
    public List<PackageDtos.Catalog> catalog(boolean onlyActive) {
        Map<Long, List<PackageDtos.CatalogItem>> items = new LinkedHashMap<>();
        jdbc.query("""
                SELECT i.package_id, s.id AS service_id, s.name, s.price, i.quantity
                  FROM service_package_items i JOIN services s ON s.id = i.service_id ORDER BY s.name
                """, rs -> {
            items.computeIfAbsent(rs.getLong("package_id"), k -> new ArrayList<>()).add(new PackageDtos.CatalogItem(
                    rs.getLong("service_id"), rs.getString("name"), rs.getBigDecimal("price"), rs.getInt("quantity")));
        });
        return jdbc.query("SELECT * FROM service_packages " + (onlyActive ? "WHERE active " : "") + "ORDER BY active DESC, name", (rs, n) -> {
            long id = rs.getLong("id");
            List<PackageDtos.CatalogItem> list = items.getOrDefault(id, List.of());
            BigDecimal regular = list.stream().map(i -> i.servicePrice().multiply(BigDecimal.valueOf(i.quantity())))
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            return new PackageDtos.Catalog(id, rs.getString("name"), rs.getString("description"), rs.getBigDecimal("price"),
                    rs.getInt("valid_days"), rs.getBoolean("active"), regular, list);
        });
    }

    @Transactional
    public PackageDtos.Catalog save(Long id, PackageDtos.SaveRequest req) {
        String name = req.name().trim();
        Long clash = jdbc.query("SELECT id FROM service_packages WHERE lower(name) = lower(?)",
                rs -> rs.next() ? rs.getLong(1) : null, name);
        if (clash != null && !clash.equals(id)) {
            throw new ConflictException("Bunday nomli paket allaqachon bor");
        }
        Long pid = id;
        String desc = req.description() == null || req.description().isBlank() ? null : req.description().trim();
        if (pid == null) {
            pid = jdbc.queryForObject("INSERT INTO service_packages (name, description, price, valid_days, active) VALUES (?, ?, ?, ?, ?) RETURNING id",
                    Long.class, name, desc, req.price(), req.validDays(), req.active());
        } else {
            int n = jdbc.update("UPDATE service_packages SET name = ?, description = ?, price = ?, valid_days = ?, active = ? WHERE id = ?",
                    name, desc, req.price(), req.validDays(), req.active(), pid);
            if (n == 0) {
                throw new NotFoundException("Paket topilmadi");
            }
            jdbc.update("DELETE FROM service_package_items WHERE package_id = ?", pid);
        }
        for (PackageDtos.ItemRequest it : req.items()) {
            Integer exists = jdbc.queryForObject("SELECT count(*) FROM services WHERE id = ?", Integer.class, it.serviceId());
            if (exists == null || exists == 0) {
                throw new NotFoundException("Xizmat topilmadi: #" + it.serviceId());
            }
            try {
                jdbc.update("INSERT INTO service_package_items (package_id, service_id, quantity) VALUES (?, ?, ?)", pid, it.serviceId(), it.quantity());
            } catch (DuplicateKeyException e) {
                throw new BadRequestException("Bir xizmat paketda ikki marta ko'rsatilgan");
            }
        }
        final Long saved = pid;
        return catalog(false).stream().filter(c -> c.id().equals(saved)).findFirst().orElseThrow();
    }

    // ---------- Sotuv ----------

    @Transactional
    public PackageDtos.Owned sell(Long staffId, PackageDtos.SellRequest req) {
        if (req.method() == PaymentMethod.PACKAGE) {
            throw new BadRequestException("To'lov usuli noto'g'ri");
        }
        PackageDtos.Catalog pack = catalog(true).stream().filter(c -> c.id().equals(req.packageId())).findFirst()
                .orElseThrow(() -> new NotFoundException("Paket topilmadi yoki sotuvda emas"));
        User patient = userRepository.findById(req.patientId()).orElseThrow(() -> new NotFoundException("Bemor topilmadi"));
        if (req.familyMemberId() != null) {
            Integer ok = jdbc.queryForObject("SELECT count(*) FROM family_members WHERE id = ? AND owner_id = ?", Integer.class,
                    req.familyMemberId(), patient.getId());
            if (ok == null || ok == 0) {
                throw new NotFoundException("Oila a'zosi topilmadi");
            }
        }
        User staff = userRepository.findById(staffId).orElseThrow(() -> new NotFoundException("Foydalanuvchi topilmadi"));
        CashShift shift = shiftService.requireOpen(staffId);
        LocalDateTime now = LocalDateTime.now(clock);
        Long ppId = jdbc.queryForObject("""
                INSERT INTO patient_packages (package_id, name, patient_id, family_member_id, price, purchased_at, expires_on, sold_by, sold_by_name)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?) RETURNING id
                """, Long.class, pack.id(), pack.name(), patient.getId(), req.familyMemberId(), pack.price(),
                Timestamp.valueOf(now), java.sql.Date.valueOf(now.toLocalDate().plusDays(pack.validDays())), staffId, staff.getFullName());
        for (PackageDtos.CatalogItem it : pack.items()) {
            jdbc.update("INSERT INTO patient_package_items (patient_package_id, service_id, service_name, total) VALUES (?, ?, ?, ?)",
                    ppId, it.serviceId(), it.serviceName(), it.quantity());
        }
        jdbc.update("INSERT INTO package_payments (patient_package_id, amount, method, shift_id, paid_at, received_by) VALUES (?, ?, ?, ?, ?, ?)",
                ppId, pack.price(), req.method().name(), shift.getId(), Timestamp.valueOf(now), staffId);
        auditService.log(AuditAction.PACKAGE_SOLD, "patient_package", ppId, pack.name() + " " + pack.price() + " " + req.method());
        return one(ppId);
    }

    /** Qaytarish: ishlatilmagan ulushga mutanosib summa (narx × qolgan / jami), joriy smena kassasidan. */
    @Transactional
    public PackageDtos.RefundResult refund(Long staffId, Long patientPackageId, String reason) {
        PackageDtos.Owned p = one(patientPackageId);
        if (!"ACTIVE".equals(p.status()) && !"EXPIRED".equals(p.status()) && !"USED_UP".equals(p.status())) {
            throw new ConflictException("Bu paket allaqachon qaytarilgan");
        }
        int total = p.items().stream().mapToInt(PackageDtos.OwnedItem::total).sum();
        int remaining = p.items().stream().mapToInt(i -> i.total() - i.used()).sum();
        if (remaining <= 0 || total <= 0) {
            throw new BadRequestException("Paket to'liq ishlatilgan, qaytariladigan summa yo'q");
        }
        if ("EXPIRED".equals(p.status())) {
            throw new BadRequestException("Muddati o'tgan paketni qaytarib bo'lmaydi");
        }
        BigDecimal amount = p.price().multiply(BigDecimal.valueOf(remaining)).divide(BigDecimal.valueOf(total), 2, RoundingMode.HALF_UP);
        CashShift shift = shiftService.requireOpen(staffId);
        String method = jdbc.queryForObject("SELECT method FROM package_payments WHERE patient_package_id = ? AND amount > 0 ORDER BY id LIMIT 1",
                String.class, patientPackageId);
        jdbc.update("INSERT INTO package_payments (patient_package_id, amount, method, shift_id, paid_at, received_by, note) VALUES (?, ?, ?, ?, ?, ?, ?)",
                patientPackageId, amount.negate(), method, shift.getId(), Timestamp.valueOf(LocalDateTime.now(clock)), staffId,
                reason == null || reason.isBlank() ? "Paket qaytarildi" : reason.trim());
        jdbc.update("UPDATE patient_package_items SET total = used WHERE patient_package_id = ?", patientPackageId);
        jdbc.update("UPDATE patient_packages SET status = 'REFUNDED' WHERE id = ?", patientPackageId);
        auditService.log(AuditAction.PACKAGE_REFUNDED, "patient_package", patientPackageId, "-" + amount);
        return new PackageDtos.RefundResult(one(patientPackageId), amount);
    }

    // ---------- Ko'rish ----------

    @Transactional(readOnly = true)
    public List<PackageDtos.Owned> forPatient(Long patientId) {
        return owned("WHERE pp.patient_id = ?", patientId);
    }

    /** Hisobdagi xizmat uchun qo'llanishi mumkin bo'lgan paketlar (qolgan soni bor, muddati o'tmagan). */
    @Transactional(readOnly = true)
    public List<PackageDtos.Owned> applicableTo(Long invoiceId) {
        Invoice inv = invoiceRepository.findById(invoiceId).orElseThrow(() -> new NotFoundException("Hisob topilmadi"));
        Appointment a = inv.getAppointment();
        if (a.getService() == null) {
            return List.of();
        }
        Long serviceId = a.getService().getId();
        return forPatient(inv.getPatient().getId()).stream()
                .filter(p -> "ACTIVE".equals(p.status()))
                .filter(p -> Objects.equals(p.familyMemberId(), a.getFamilyMemberId()))
                .filter(p -> p.items().stream().anyMatch(i -> i.serviceId().equals(serviceId) && i.used() < i.total()))
                .toList();
    }

    // ---------- Hisobga qo'llash ----------

    @Transactional
    public InvoiceResponse apply(Long staffId, Long invoiceId, Long patientPackageId) {
        Invoice invoice = invoiceRepository.lockById(invoiceId).orElseThrow(() -> new NotFoundException("Hisob topilmadi"));
        if (invoice.getStatus() == InvoiceStatus.CANCELLED) {
            throw new BadRequestException("Bekor qilingan hisobga paket qo'llab bo'lmaydi");
        }
        BigDecimal debt = invoice.debt();
        if (debt.signum() <= 0) {
            throw new BadRequestException("Hisob to'liq to'langan");
        }
        Appointment a = invoice.getAppointment();
        if (a.getService() == null) {
            throw new BadRequestException("Qabulda xizmat tanlanmagan: paket xizmat bo'yicha qo'llanadi");
        }
        PackageDtos.Owned p = one(patientPackageId);
        if (!p.patientId().equals(invoice.getPatient().getId()) || !Objects.equals(p.familyMemberId(), a.getFamilyMemberId())) {
            throw new BadRequestException("Bu paket boshqa bemorga tegishli");
        }
        if (!"ACTIVE".equals(p.status())) {
            throw new BadRequestException("Paket faol emas (muddati o'tgan, tugagan yoki qaytarilgan)");
        }
        Long itemId = jdbc.query("SELECT id FROM patient_package_items WHERE patient_package_id = ? AND service_id = ? AND used < total FOR UPDATE",
                rs -> rs.next() ? rs.getLong(1) : null, patientPackageId, a.getService().getId());
        if (itemId == null) {
            throw new BadRequestException("Paketda bu xizmat qolmagan");
        }
        User staff = userRepository.findById(staffId).orElseThrow(() -> new NotFoundException("Foydalanuvchi topilmadi"));
        Payment pay = new Payment();
        pay.setInvoice(invoice);
        pay.setAmount(debt);
        pay.setMethod(PaymentMethod.PACKAGE);
        pay.setPaidAt(LocalDateTime.now(clock));
        pay.setReceivedBy(staffId);
        pay.setReceivedByName(staff.getFullName());
        pay.setNote("Paket: " + p.name());
        paymentRepository.save(pay);
        invoice.setPaid(invoice.getPaid().add(debt));
        invoice.setStatus(InvoiceStatus.PAID);
        jdbc.update("UPDATE patient_package_items SET used = used + 1 WHERE id = ?", itemId);
        jdbc.update("INSERT INTO package_usages (patient_package_item_id, invoice_id, used_at) VALUES (?, ?, ?)",
                itemId, invoiceId, Timestamp.valueOf(LocalDateTime.now(clock)));
        auditService.log(AuditAction.PACKAGE_USED, "invoice", invoiceId, p.name());
        return billingService.get(invoiceId);
    }

    /** Paketdan qo'llashni bekor qilish: xizmat paketga qaytadi, hisob yana to'lanmagan bo'ladi. */
    @Transactional
    public InvoiceResponse release(Long staffId, Long invoiceId) {
        Invoice invoice = invoiceRepository.lockById(invoiceId).orElseThrow(() -> new NotFoundException("Hisob topilmadi"));
        Long itemId = jdbc.query("SELECT patient_package_item_id FROM package_usages WHERE invoice_id = ?",
                rs -> rs.next() ? rs.getLong(1) : null, invoiceId);
        if (itemId == null) {
            throw new BadRequestException("Bu hisobga paket qo'llanmagan");
        }
        BigDecimal given = paymentRepository.findForInvoice(invoiceId).stream()
                .filter(p -> p.getMethod() == PaymentMethod.PACKAGE).map(Payment::getAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        User staff = userRepository.findById(staffId).orElseThrow(() -> new NotFoundException("Foydalanuvchi topilmadi"));
        Payment back = new Payment();
        back.setInvoice(invoice);
        back.setAmount(given.negate());
        back.setMethod(PaymentMethod.PACKAGE);
        back.setPaidAt(LocalDateTime.now(clock));
        back.setReceivedBy(staffId);
        back.setReceivedByName(staff.getFullName());
        back.setNote("Paketdan qo'llash bekor qilindi");
        paymentRepository.save(back);
        invoice.setPaid(invoice.getPaid().subtract(given));
        invoice.setStatus(invoice.getPaid().signum() == 0 ? InvoiceStatus.UNPAID : InvoiceStatus.PARTIAL);
        jdbc.update("UPDATE patient_package_items SET used = used - 1 WHERE id = ?", itemId);
        jdbc.update("DELETE FROM package_usages WHERE invoice_id = ?", invoiceId);
        auditService.log(AuditAction.PACKAGE_USED, "invoice", invoiceId, "bekor qilindi");
        return billingService.get(invoiceId);
    }

    // ---------- yordamchi ----------

    private PackageDtos.Owned one(Long id) {
        return owned("WHERE pp.id = ?", id).stream().findFirst().orElseThrow(() -> new NotFoundException("Paket topilmadi"));
    }

    private List<PackageDtos.Owned> owned(String where, Object arg) {
        Map<Long, List<PackageDtos.OwnedItem>> items = new LinkedHashMap<>();
        jdbc.query("SELECT i.* FROM patient_package_items i JOIN patient_packages pp ON pp.id = i.patient_package_id " + where + " ORDER BY i.id", rs -> {
            items.computeIfAbsent(rs.getLong("patient_package_id"), k -> new ArrayList<>()).add(new PackageDtos.OwnedItem(
                    rs.getLong("id"), rs.getLong("service_id"), rs.getString("service_name"), rs.getInt("total"), rs.getInt("used")));
        }, arg);
        LocalDate today = LocalDate.now(clock);
        return jdbc.query("""
                SELECT pp.*, COALESCE(fm.full_name, u.full_name) AS person_name
                  FROM patient_packages pp JOIN users u ON u.id = pp.patient_id
                  LEFT JOIN family_members fm ON fm.id = pp.family_member_id
                """ + where + " ORDER BY pp.purchased_at DESC", (rs, n) -> {
            long id = rs.getLong("id");
            List<PackageDtos.OwnedItem> list = items.getOrDefault(id, List.of());
            int remaining = list.stream().mapToInt(i -> i.total() - i.used()).sum();
            LocalDate expires = rs.getDate("expires_on").toLocalDate();
            String status = "REFUNDED".equals(rs.getString("status")) ? "REFUNDED"
                    : expires.isBefore(today) ? "EXPIRED" : remaining == 0 ? "USED_UP" : "ACTIVE";
            long fm = rs.getLong("family_member_id");
            return new PackageDtos.Owned(id, rs.getString("name"), rs.getLong("patient_id"), rs.wasNull() ? null : fm,
                    rs.getString("person_name"), rs.getBigDecimal("price"), rs.getTimestamp("purchased_at").toLocalDateTime(),
                    expires, status, remaining, list);
        }, arg);
    }
}
