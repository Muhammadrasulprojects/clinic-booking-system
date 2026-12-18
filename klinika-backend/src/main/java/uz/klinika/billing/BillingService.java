package uz.klinika.billing;

import uz.klinika.common.World;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import uz.klinika.appointment.Appointment;
import uz.klinika.appointment.AppointmentRepository;
import uz.klinika.appointment.AppointmentStatus;
import uz.klinika.audit.AuditAction;
import uz.klinika.audit.AuditService;
import uz.klinika.common.BadRequestException;
import uz.klinika.common.ConflictException;
import uz.klinika.common.NotFoundException;
import uz.klinika.promo.PromoService;
import uz.klinika.user.User;
import uz.klinika.user.UserRepository;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Kassa. Hisob-faktura qabul uchun ochiladi, to'lovlar (qisman ham) unga qabul qilinadi.
 * Pul bilan bog'liq har bir amal audit jurnaliga yoziladi. To'lov yozuvlari o'zgarmaydi va o'chirilmaydi.
 */
@Service
@RequiredArgsConstructor
public class BillingService {

    private static final BigDecimal ZERO = BigDecimal.ZERO.setScale(2);

    private final InvoiceRepository invoiceRepository;
    private final World world;
    private final PaymentRepository paymentRepository;
    private final AppointmentRepository appointmentRepository;
    private final UserRepository userRepository;
    private final AuditService auditService;
    private final ShiftService shiftService;
    private final PromoService promoService;
    private final ReceiptPdfService receiptPdfService;
    private final Clock clock;

    @Transactional
    public InvoiceResponse create(Long staffId, CreateInvoiceRequest req) {
        Appointment a = appointmentRepository.findWithDetailsById(req.appointmentId())
                .orElseThrow(() -> new NotFoundException("Qabul topilmadi"));
        world.check(a.getPatient());
        if (a.getStatus() == AppointmentStatus.CANCELLED || a.getStatus() == AppointmentStatus.NO_SHOW) {
            throw new BadRequestException("Bekor qilingan yoki kelmagan qabul uchun hisob ochib bo'lmaydi");
        }
        var existing = invoiceRepository.findByAppointment(a.getId());
        if (existing.isPresent()) {
            if (existing.get().getStatus() != InvoiceStatus.CANCELLED) {
                throw new ConflictException("Bu qabul uchun hisob allaqachon ochilgan");
            }
            // Bekor qilingan hisob (unda to'lov yo'q): o'rniga yangisi ochiladi
            invoiceRepository.delete(existing.get());
            invoiceRepository.flush();
        }
        BigDecimal amount = a.getPrice() != null ? a.getPrice() : req.amount();
        if (amount == null) {
            throw new BadRequestException("Qabulda narx yo'q: hisob summasini kiriting");
        }
        BigDecimal discount = req.discount() == null ? ZERO : req.discount();
        if (discount.compareTo(amount) > 0) {
            throw new BadRequestException("Chegirma hisob summasidan oshmasin");
        }
        Invoice invoice = new Invoice();
        invoice.setAppointment(a);
        invoice.setPatient(a.getPatient());
        invoice.setDoctor(a.getDoctor());
        invoice.setDescription(a.getServiceName() != null ? a.getServiceName() : "Qabul");
        invoice.setAmount(amount.setScale(2, RoundingMode.HALF_UP));
        invoice.setDiscount(discount.setScale(2, RoundingMode.HALF_UP));
        invoice.setPaid(ZERO);
        invoice.setStatus(invoice.payable().signum() == 0 ? InvoiceStatus.PAID : InvoiceStatus.UNPAID);
        invoice.setCreatedBy(staffId);
        invoiceRepository.save(invoice);
        auditService.log(AuditAction.INVOICE_CREATED, "invoice", invoice.getId(),
                "qabul #" + a.getId() + ", summa " + invoice.getAmount() + ", chegirma " + invoice.getDiscount());
        return InvoiceResponse.from(invoice, List.of());
    }

    @Transactional
    public InvoiceResponse pay(Long staffId, Long invoiceId, PayRequest req) {
        Invoice invoice = invoiceRepository.lockById(invoiceId)
                .orElseThrow(() -> new NotFoundException("Hisob topilmadi"));
        world.check(invoice.getPatient());
        if (invoice.getStatus() == InvoiceStatus.CANCELLED) {
            throw new BadRequestException("Bekor qilingan hisobga to'lov qabul qilib bo'lmaydi");
        }
        if (req.method() == PaymentMethod.PACKAGE) {
            throw new BadRequestException("Bu to'lov usuli endi ishlatilmaydi");
        }
        BigDecimal amount = req.amount().setScale(2, RoundingMode.HALF_UP);
        if (amount.signum() <= 0) {
            throw new BadRequestException("To'lov summasi 0 dan katta bo'lsin");
        }
        BigDecimal debt = invoice.debt();
        if (debt.signum() == 0) {
            throw new BadRequestException("Hisob to'liq to'langan");
        }
        if (amount.compareTo(debt) > 0) {
            throw new BadRequestException("To'lov qoldiqdan oshib ketdi. Qoldiq: " + debt.stripTrailingZeros().toPlainString());
        }
        User staff = userRepository.findById(staffId).orElseThrow(() -> new NotFoundException("Foydalanuvchi topilmadi"));
        CashShift shift = shiftService.requireOpen(staffId);

        Payment payment = new Payment();
        payment.setInvoice(invoice);
        payment.setAmount(amount);
        payment.setMethod(req.method());
        payment.setPaidAt(LocalDateTime.now(clock));
        payment.setReceivedBy(staffId);
        payment.setReceivedByName(staff.getFullName());
        payment.setShiftId(shift.getId());
        paymentRepository.save(payment);

        invoice.setPaid(invoice.getPaid().add(amount));
        invoice.setStatus(invoice.debt().signum() == 0 ? InvoiceStatus.PAID : InvoiceStatus.PARTIAL);
        auditService.log(AuditAction.PAYMENT_RECEIVED, "invoice", invoice.getId(),
                amount.toPlainString() + " " + req.method());
        promoService.onInvoicePaid(invoice);
        return get(invoice.getId());
    }

    /**
     * Pulni qaytarish: manfiy to'lov yoziladi, shuning uchun kassa, tushum va ish haqi hisobotlari o'zgarishsiz
     * to'g'ri chiqadi. Qaytarilgan summa shu hisobga to'langan summadan oshmaydi; sabab majburiy.
     */
    @Transactional
    public InvoiceResponse refund(Long staffId, Long invoiceId, RefundRequest req) {
        Invoice invoice = invoiceRepository.lockById(invoiceId)
                .orElseThrow(() -> new NotFoundException("Hisob topilmadi"));
        world.check(invoice.getPatient());
        if (req.method() == PaymentMethod.PACKAGE) {
            throw new BadRequestException("Bu to'lov usuli endi ishlatilmaydi");
        }
        BigDecimal amount = req.amount().setScale(2, RoundingMode.HALF_UP);
        if (amount.compareTo(invoice.getPaid()) > 0) {
            throw new BadRequestException("Qaytariladigan summa to'langan summadan ("
                    + invoice.getPaid().stripTrailingZeros().toPlainString() + ") oshmasin");
        }
        User staff = userRepository.findById(staffId).orElseThrow(() -> new NotFoundException("Foydalanuvchi topilmadi"));
        CashShift shift = shiftService.requireOpen(staffId);

        Payment refund = new Payment();
        refund.setInvoice(invoice);
        refund.setAmount(amount.negate());
        refund.setMethod(req.method());
        refund.setPaidAt(LocalDateTime.now(clock));
        refund.setReceivedBy(staffId);
        refund.setReceivedByName(staff.getFullName());
        refund.setNote(req.reason().trim());
        refund.setShiftId(shift.getId());
        paymentRepository.save(refund);

        invoice.setPaid(invoice.getPaid().subtract(amount));
        invoice.setStatus(invoice.getPaid().signum() == 0 ? InvoiceStatus.UNPAID : InvoiceStatus.PARTIAL);
        auditService.log(AuditAction.PAYMENT_REFUNDED, "invoice", invoice.getId(),
                "-" + amount.toPlainString() + " " + req.method() + ": " + req.reason().trim());
        return get(invoice.getId());
    }

    /** Faqat hech qanday to'lov olinmagan hisobni bekor qilish mumkin. */
    @Transactional
    public InvoiceResponse cancel(Long invoiceId) {
        Invoice invoice = invoiceRepository.lockById(invoiceId)
                .orElseThrow(() -> new NotFoundException("Hisob topilmadi"));
        world.check(invoice.getPatient());
        if (invoice.getStatus() == InvoiceStatus.CANCELLED) {
            throw new BadRequestException("Hisob allaqachon bekor qilingan");
        }
        if (invoice.getPaid().signum() > 0) {
            throw new BadRequestException("To'lov qabul qilingan hisobni bekor qilib bo'lmaydi");
        }
        promoService.release(invoice); // promo-kod chegirmasi bo'lsa, qaytariladi
        invoice.setStatus(InvoiceStatus.CANCELLED);
        auditService.log(AuditAction.INVOICE_CANCELLED, "invoice", invoice.getId(), null);
        return get(invoice.getId());
    }

    @Transactional(readOnly = true)
    public InvoiceResponse get(Long id) {
        Invoice invoice = invoiceRepository.findDetailedById(id)
                .orElseThrow(() -> new NotFoundException("Hisob topilmadi"));
        world.check(invoice.getPatient());
        List<PaymentResponse> payments = paymentRepository.findForInvoice(id).stream().map(PaymentResponse::from).toList();
        return InvoiceResponse.from(invoice, payments);
    }

    @Transactional(readOnly = true)
    public byte[] receipt(Long invoiceId) {
        return receiptPdfService.build(get(invoiceId));
    }

    /** Bemor faqat o'z hisobining chekini oladi. */
    @Transactional(readOnly = true)
    public byte[] receiptForPatient(Long patientId, Long invoiceId) {
        InvoiceResponse inv = get(invoiceId);
        if (!inv.patientId().equals(patientId)) {
            throw new NotFoundException("Hisob topilmadi");
        }
        return receiptPdfService.build(inv);
    }

    /** 16.11: bemor o'z hisobini to'lovlar tarixi bilan ochadi. */
    @Transactional(readOnly = true)
    public InvoiceResponse getForPatient(Long patientId, Long invoiceId) {
        InvoiceResponse inv = get(invoiceId);
        if (!inv.patientId().equals(patientId)) {
            throw new NotFoundException("Hisob topilmadi");
        }
        return inv;
    }

    /** Berilgan kundagi qabullarning hisoblari (qabul bo'yicha qidirish uchun). */
    @Transactional(readOnly = true)
    public List<InvoiceResponse> forDay(LocalDate date) {
        LocalDate day = date == null ? LocalDate.now(clock) : date;
        return invoiceRepository.findForDay(day.atStartOfDay(), day.plusDays(1).atStartOfDay(), world.demo()).stream()
                .map(InvoiceResponse::from).toList();
    }

    /** To'lanmagan va qisman to'langan hisoblar (qarzdorlar), eng yangisi birinchi. */
    @Transactional(readOnly = true)
    public List<InvoiceResponse> debts() {
        return invoiceRepository.findDebts(world.demo(), PageRequest.of(0, 200)).stream().map(InvoiceResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public List<InvoiceResponse> mine(Long patientId) {
        return invoiceRepository.findForPatient(patientId).stream().map(InvoiceResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public CashReport cash(LocalDate date) {
        LocalDate day = date == null ? LocalDate.now(clock) : date;
        List<Payment> payments = paymentRepository.findBetween(day.atStartOfDay(), day.plusDays(1).atStartOfDay(), world.demo());

        BigDecimal total = ZERO;
        Map<PaymentMethod, BigDecimal> byMethod = new EnumMap<>(PaymentMethod.class);
        for (PaymentMethod m : PaymentMethod.values()) byMethod.put(m, ZERO);
        Map<String, BigDecimal> byCashier = new LinkedHashMap<>();
        List<CashReport.Row> rows = new ArrayList<>();
        for (Payment p : payments) {
            total = total.add(p.getAmount());
            byMethod.merge(p.getMethod(), p.getAmount(), BigDecimal::add);
            byCashier.merge(p.getReceivedByName(), p.getAmount(), BigDecimal::add);
            rows.add(new CashReport.Row(p.getId(), p.getInvoice().getId(),
                    p.getInvoice().getAppointment().getPersonName(), p.getAmount(), p.getMethod(), p.getPaidAt(),
                    p.getReceivedByName(), p.getNote()));
        }
        List<CashReport.CashierTotal> cashiers = byCashier.entrySet().stream()
                .map(e -> new CashReport.CashierTotal(e.getKey(), e.getValue())).toList();
        return new CashReport(day, total, byMethod, cashiers, rows);
    }
}
