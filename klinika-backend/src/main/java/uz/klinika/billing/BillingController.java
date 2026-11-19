package uz.klinika.billing;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import uz.klinika.security.CurrentUser;

import java.time.LocalDate;
import java.util.List;

/** Kassa: /api/reception/** (registrator va admin). */
@RestController
@RequestMapping("/api/reception")
@RequiredArgsConstructor
public class BillingController {

    private final BillingService billingService;
    private final ShiftService shiftService;

    @GetMapping("/invoices")
    public List<InvoiceResponse> forDay(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return billingService.forDay(date);
    }

    @GetMapping("/invoices/debts")
    public List<InvoiceResponse> debts() {
        return billingService.debts();
    }

    @GetMapping("/invoices/{id}")
    public InvoiceResponse get(@PathVariable Long id) {
        return billingService.get(id);
    }

    @PostMapping("/invoices")
    @ResponseStatus(HttpStatus.CREATED)
    public InvoiceResponse create(@AuthenticationPrincipal CurrentUser current,
                                  @Valid @RequestBody CreateInvoiceRequest req) {
        return billingService.create(current.id(), req);
    }

    @PostMapping("/invoices/{id}/payments")
    @ResponseStatus(HttpStatus.CREATED)
    public InvoiceResponse pay(@AuthenticationPrincipal CurrentUser current, @PathVariable Long id,
                               @Valid @RequestBody PayRequest req) {
        return billingService.pay(current.id(), id, req);
    }

    @PostMapping("/invoices/{id}/refunds")
    @ResponseStatus(HttpStatus.CREATED)
    public InvoiceResponse refund(@AuthenticationPrincipal CurrentUser current, @PathVariable Long id,
                                  @Valid @RequestBody RefundRequest req) {
        return billingService.refund(current.id(), id, req);
    }

    @GetMapping("/invoices/{id}/receipt")
    public ResponseEntity<byte[]> receipt(@PathVariable Long id) {
        return pdf(billingService.receipt(id), id);
    }

    // ---- Kassa smenasi ----

    @GetMapping("/shifts/current")
    public ResponseEntity<ShiftResponse> currentShift(@AuthenticationPrincipal CurrentUser current) {
        return shiftService.current(current.id()).map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.noContent().build());
    }

    @PostMapping("/shifts/open")
    @ResponseStatus(HttpStatus.CREATED)
    public ShiftResponse openShift(@AuthenticationPrincipal CurrentUser current,
                                   @Valid @RequestBody ShiftRequests.Open req) {
        return shiftService.open(current.id(), req);
    }

    @PostMapping("/shifts/{id}/close")
    public ShiftResponse closeShift(@AuthenticationPrincipal CurrentUser current, @PathVariable Long id,
                                    @Valid @RequestBody ShiftRequests.Close req) {
        return shiftService.close(current.id(), current.role(), id, req);
    }

    @GetMapping("/shifts")
    public List<ShiftResponse> shifts(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return shiftService.list(from, to);
    }

    static ResponseEntity<byte[]> pdf(byte[] body, Long invoiceId) {
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.inline().filename("baxamed-chek-" + invoiceId + ".pdf").build().toString())
                .header(HttpHeaders.CACHE_CONTROL, "no-store")
                .body(body);
    }

    @PatchMapping("/invoices/{id}/cancel")
    public InvoiceResponse cancel(@PathVariable Long id) {
        return billingService.cancel(id);
    }

    @GetMapping("/cash")
    public CashReport cash(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return billingService.cash(date);
    }
}
