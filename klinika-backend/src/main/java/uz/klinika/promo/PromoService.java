package uz.klinika.promo;

import uz.klinika.common.World;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import uz.klinika.audit.AuditAction;
import uz.klinika.audit.AuditService;
import uz.klinika.billing.Invoice;
import uz.klinika.billing.InvoiceRepository;
import uz.klinika.billing.InvoiceStatus;
import uz.klinika.common.BadRequestException;
import uz.klinika.common.ConflictException;
import uz.klinika.common.NotFoundException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.security.SecureRandom;
import java.sql.Date;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Promo-kodlar, hisobga chegirma qo'llash va "do'stingni chaqir" mukofotlari. */
@Service
@RequiredArgsConstructor
public class PromoService {

    private static final String ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private static final SecureRandom RANDOM = new SecureRandom();

    private final JdbcTemplate jdbc;
    private final World world;
    private final InvoiceRepository invoiceRepository;
    private final AuditService auditService;
    private final Clock clock;

    /** Do'st birinchi marta to'laganda, ikkalasiga beriladigan kupon: foiz va eng ko'p chegirma (so'm). */
    @Value("${app.referral.percent:10}")
    private int rewardPercent;
    @Value("${app.referral.max-discount:100000}")
    private BigDecimal rewardMax;
    @Value("${app.referral.valid-days:90}")
    private int rewardDays;

    // ---------- Admin ----------

    @Transactional(readOnly = true)
    public List<PromoDtos.Promo> list() {
        return jdbc.query("""
                SELECT p.*, u.full_name AS owner_name FROM promo_codes p LEFT JOIN users u ON u.id = p.owner_patient_id
                 ORDER BY (p.source <> 'MANUAL'), p.active DESC, p.created_at DESC LIMIT 300
                """, (rs, n) -> {
            java.sql.Date from = rs.getDate("valid_from");
            java.sql.Date to = rs.getDate("valid_to");
            int max = rs.getInt("max_uses");
            Integer maxUses = rs.wasNull() ? null : max;
            return new PromoDtos.Promo(rs.getLong("id"), rs.getString("code"), rs.getString("description"), rs.getString("kind"),
                    rs.getBigDecimal("value"), rs.getBigDecimal("min_amount"), rs.getBigDecimal("max_discount"),
                    from == null ? null : from.toLocalDate(), to == null ? null : to.toLocalDate(), maxUses,
                    rs.getInt("used_count"), rs.getBoolean("once_per_patient"), rs.getString("owner_name"),
                    rs.getString("source"), rs.getBoolean("active"));
        });
    }

    @Transactional
    public void save(Long id, PromoDtos.SaveRequest req) {
        String code = req.code().trim().toUpperCase(Locale.ROOT);
        if ("PERCENT".equals(req.kind()) && req.value().compareTo(BigDecimal.valueOf(100)) > 0) {
            throw new BadRequestException("Foiz 100 dan oshmasin");
        }
        if (req.validFrom() != null && req.validTo() != null && req.validTo().isBefore(req.validFrom())) {
            throw new BadRequestException("Tugash sanasi boshlanishidan oldin bo'lishi mumkin emas");
        }
        BigDecimal min = req.minAmount() == null ? BigDecimal.ZERO : req.minAmount();
        Date from = req.validFrom() == null ? null : Date.valueOf(req.validFrom());
        Date to = req.validTo() == null ? null : Date.valueOf(req.validTo());
        String desc = req.description() == null || req.description().isBlank() ? null : req.description().trim();
        try {
            if (id == null) {
                jdbc.update("""
                        INSERT INTO promo_codes (code, description, kind, value, min_amount, max_discount, valid_from, valid_to,
                                                 max_uses, once_per_patient, active) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                        """, code, desc, req.kind(), req.value(), min, req.maxDiscount(), from, to, req.maxUses(),
                        req.oncePerPatient(), req.active());
            } else {
                int n = jdbc.update("""
                        UPDATE promo_codes SET code = ?, description = ?, kind = ?, value = ?, min_amount = ?, max_discount = ?,
                               valid_from = ?, valid_to = ?, max_uses = ?, once_per_patient = ?, active = ? WHERE id = ?
                        """, code, desc, req.kind(), req.value(), min, req.maxDiscount(), from, to, req.maxUses(),
                        req.oncePerPatient(), req.active(), id);
                if (n == 0) {
                    throw new NotFoundException("Promo-kod topilmadi");
                }
            }
        } catch (DuplicateKeyException e) {
            throw new ConflictException("Bunday kod allaqachon bor");
        }
        auditService.log(AuditAction.PROMO_SAVED, "promo", id, code);
    }

    // ---------- Hisobga qo'llash ----------

    @Transactional
    public void apply(Long invoiceId, String rawCode) {
        Invoice invoice = invoiceRepository.lockById(invoiceId).orElseThrow(() -> new NotFoundException("Hisob topilmadi"));
        world.check(invoice.getPatient());
        if (invoice.getStatus() == InvoiceStatus.CANCELLED) {
            throw new BadRequestException("Bekor qilingan hisobga chegirma qo'llab bo'lmaydi");
        }
        if (invoice.getPaid().signum() != 0) {
            throw new BadRequestException("To'lov olingan hisobga promo-kod qo'llab bo'lmaydi");
        }
        if (invoice.getDiscount().signum() > 0) {
            throw new ConflictException("Bu hisobda chegirma allaqachon bor");
        }
        String code = rawCode.trim().toUpperCase(Locale.ROOT);
        Map<String, Object> p = jdbc.queryForList("SELECT * FROM promo_codes WHERE code = ? FOR UPDATE", code).stream().findFirst()
                .orElseThrow(() -> new BadRequestException("Bunday promo-kod yo'q"));
        LocalDate today = LocalDate.now(clock);
        if (!(Boolean) p.get("active")) {
            throw new BadRequestException("Promo-kod faol emas");
        }
        Date from = (Date) p.get("valid_from");
        Date to = (Date) p.get("valid_to");
        if ((from != null && today.isBefore(from.toLocalDate())) || (to != null && today.isAfter(to.toLocalDate()))) {
            throw new BadRequestException("Promo-kodning amal qilish muddati mos emas");
        }
        Number maxUses = (Number) p.get("max_uses");
        if (maxUses != null && ((Number) p.get("used_count")).intValue() >= maxUses.intValue()) {
            throw new BadRequestException("Promo-kod limiti tugagan");
        }
        Number owner = (Number) p.get("owner_patient_id");
        if (owner != null && owner.longValue() != invoice.getPatient().getId()) {
            throw new BadRequestException("Bu kupon boshqa bemorga tegishli");
        }
        Long promoId = ((Number) p.get("id")).longValue();
        if ((Boolean) p.get("once_per_patient")) {
            Integer used = jdbc.queryForObject("SELECT count(*) FROM promo_redemptions WHERE promo_id = ? AND patient_id = ?",
                    Integer.class, promoId, invoice.getPatient().getId());
            if (used != null && used > 0) {
                throw new BadRequestException("Bu bemor promo-koddan allaqachon foydalangan");
            }
        }
        BigDecimal amount = invoice.getAmount();
        BigDecimal min = (BigDecimal) p.get("min_amount");
        if (amount.compareTo(min) < 0) {
            throw new BadRequestException("Promo-kod " + min.stripTrailingZeros().toPlainString() + " so'mdan yuqori hisoblarga amal qiladi");
        }
        BigDecimal value = (BigDecimal) p.get("value");
        BigDecimal discount = "PERCENT".equals(p.get("kind"))
                ? amount.multiply(value).divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP)
                : value;
        BigDecimal cap = (BigDecimal) p.get("max_discount");
        if (cap != null && discount.compareTo(cap) > 0) {
            discount = cap;
        }
        discount = discount.min(amount).setScale(2, RoundingMode.HALF_UP);

        invoice.setDiscount(discount);
        if (invoice.payable().signum() == 0) {
            invoice.setStatus(InvoiceStatus.PAID);
        }
        jdbc.update("INSERT INTO promo_redemptions (promo_id, invoice_id, patient_id, discount, created_at) VALUES (?, ?, ?, ?, ?)",
                promoId, invoiceId, invoice.getPatient().getId(), discount, Timestamp.valueOf(LocalDateTime.now(clock)));
        jdbc.update("UPDATE promo_codes SET used_count = used_count + 1 WHERE id = ?", promoId);
        auditService.log(AuditAction.PROMO_APPLIED, "invoice", invoiceId, code + " -" + discount);
    }

    @Transactional
    public void remove(Long invoiceId) {
        Invoice invoice = invoiceRepository.lockById(invoiceId).orElseThrow(() -> new NotFoundException("Hisob topilmadi"));
        world.check(invoice.getPatient());
        if (invoice.getPaid().signum() != 0) {
            throw new BadRequestException("To'lov olingan hisobdagi chegirmani olib tashlab bo'lmaydi");
        }
        if (!release(invoice)) {
            throw new BadRequestException("Bu hisobda promo-kod yo'q");
        }
        invoice.setStatus(InvoiceStatus.UNPAID);
        auditService.log(AuditAction.PROMO_REMOVED, "invoice", invoiceId, null);
    }

    /** Hisob bekor qilinganda yoki promo olib tashlanganda: chegirma qaytadi, kod limiti qayta ochiladi. */
    @Transactional
    public boolean release(Invoice invoice) {
        Long promoId = jdbc.query("SELECT promo_id FROM promo_redemptions WHERE invoice_id = ?",
                rs -> rs.next() ? rs.getLong(1) : null, invoice.getId());
        if (promoId == null) {
            return false;
        }
        jdbc.update("DELETE FROM promo_redemptions WHERE invoice_id = ?", invoice.getId());
        jdbc.update("UPDATE promo_codes SET used_count = GREATEST(used_count - 1, 0) WHERE id = ?", promoId);
        invoice.setDiscount(BigDecimal.ZERO.setScale(2));
        return true;
    }

    // ---------- Do'stingni chaqir ----------

    /** Ro'yxatdan o'tish formasidagi taklif kodi mavjudmi (16.9: noto'g'ri kod jim o'tib ketmaydi). */
    @Transactional(readOnly = true)
    public boolean referralCodeExists(String rawCode) {
        if (rawCode == null || rawCode.isBlank()) return false;
        Integer n = jdbc.queryForObject("SELECT count(*) FROM users WHERE referral_code = ?", Integer.class,
                rawCode.trim().toUpperCase(Locale.ROOT));
        return n != null && n > 0;
    }

    /** Ro'yxatdan o'tishda: taklif kodi to'g'ri bo'lsa, bemor taklif qilgan odamga bog'lanadi. */
    @Transactional
    public void attachInviter(Long newUserId, String rawCode) {
        if (rawCode == null || rawCode.isBlank()) {
            return;
        }
        jdbc.update("UPDATE users SET referred_by = (SELECT id FROM users WHERE referral_code = ? AND id <> ?) WHERE id = ?",
                rawCode.trim().toUpperCase(Locale.ROOT), newUserId, newUserId);
    }

    @Transactional
    public PromoDtos.Invite invite(Long userId) {
        String code = jdbc.queryForObject("SELECT referral_code FROM users WHERE id = ?", String.class, userId);
        if (code == null) {
            code = newReferralCode(userId);
        }
        Integer invited = jdbc.queryForObject("SELECT count(*) FROM users WHERE referred_by = ?", Integer.class, userId);
        Integer rewarded = jdbc.queryForObject("SELECT count(*) FROM promo_codes WHERE owner_patient_id = ? AND source = 'REFERRAL_INVITER'",
                Integer.class, userId);
        List<PromoDtos.Coupon> coupons = jdbc.query("""
                SELECT code, kind, value, max_discount, valid_to, source FROM promo_codes
                 WHERE owner_patient_id = ? AND active AND (max_uses IS NULL OR used_count < max_uses)
                   AND (valid_to IS NULL OR valid_to >= ?) ORDER BY created_at DESC
                """, (rs, n) -> new PromoDtos.Coupon(rs.getString("code"), rs.getString("kind"), rs.getBigDecimal("value"),
                rs.getBigDecimal("max_discount"), rs.getDate("valid_to") == null ? null : rs.getDate("valid_to").toLocalDate(),
                rs.getString("source")), userId, Date.valueOf(LocalDate.now(clock)));
        return new PromoDtos.Invite(code, invited == null ? 0 : invited, rewarded == null ? 0 : rewarded, rewardPercent, coupons);
    }

    /** Hisob to'liq to'langanda chaqiriladi: do'stning birinchi to'lovida ikkala tomonga kupon beriladi. */
    @Transactional
    public void onInvoicePaid(Invoice invoice) {
        if (invoice.getStatus() != InvoiceStatus.PAID || invoice.payable().signum() <= 0) {
            return;
        }
        Long patientId = invoice.getPatient().getId();
        Long inviter = jdbc.query("SELECT referred_by FROM users WHERE id = ?", rs -> {
            if (!rs.next()) {
                return null;
            }
            long v = rs.getLong(1);
            return rs.wasNull() ? null : v;
        }, patientId);
        if (inviter == null) {
            return;
        }
        Integer already = jdbc.queryForObject("SELECT count(*) FROM promo_codes WHERE owner_patient_id = ? AND source = 'REFERRAL_INVITEE'",
                Integer.class, patientId);
        if (already != null && already > 0) {
            return;
        }
        issueReward(patientId, "REFERRAL_INVITEE", "Do'st taklifi: birinchi tashrif uchun");
        issueReward(inviter, "REFERRAL_INVITER", "Do'st taklifi: do'stingiz tashrif buyurdi");
    }

    private void issueReward(Long ownerId, String source, String description) {
        LocalDate until = LocalDate.now(clock).plusDays(rewardDays);
        for (int attempt = 0; attempt < 5; attempt++) {
            try {
                jdbc.update("""
                        INSERT INTO promo_codes (code, description, kind, value, max_discount, valid_to, max_uses, once_per_patient,
                                                 owner_patient_id, source) VALUES (?, ?, 'PERCENT', ?, ?, ?, 1, TRUE, ?, ?)
                        """, "BM" + randomPart(6), description, BigDecimal.valueOf(rewardPercent), rewardMax, Date.valueOf(until), ownerId, source);
                return;
            } catch (DuplicateKeyException e) {
                // kod to'qnashdi: qayta urinamiz
            }
        }
    }

    private String newReferralCode(Long userId) {
        for (int attempt = 0; attempt < 8; attempt++) {
            String code = randomPart(8);
            try {
                jdbc.update("UPDATE users SET referral_code = ? WHERE id = ? AND referral_code IS NULL", code, userId);
                return jdbc.queryForObject("SELECT referral_code FROM users WHERE id = ?", String.class, userId);
            } catch (DuplicateKeyException e) {
                // to'qnashdi
            }
        }
        throw new IllegalStateException("Taklif kodini yaratib bo'lmadi");
    }

    private static String randomPart(int n) {
        StringBuilder sb = new StringBuilder(n);
        for (int i = 0; i < n; i++) {
            sb.append(ALPHABET.charAt(RANDOM.nextInt(ALPHABET.length())));
        }
        return sb.toString();
    }
}
