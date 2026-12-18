package uz.klinika.billing;

import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import uz.klinika.security.CurrentUser;

import java.util.List;

/** Bemor o'z hisoblarini ko'radi (faqat o'qish). /api/appointments/** faqat PATIENT uchun. */
@RestController
@RequestMapping("/api/appointments/invoices")
@RequiredArgsConstructor
public class PatientBillingController {

    private final BillingService billingService;

    @GetMapping
    public List<InvoiceResponse> mine(@AuthenticationPrincipal CurrentUser current) {
        return billingService.mine(current.id());
    }

    @GetMapping("/{id}")
    public InvoiceResponse one(@AuthenticationPrincipal CurrentUser current, @PathVariable Long id) {
        return billingService.getForPatient(current.id(), id);
    }

    @GetMapping("/{id}/receipt")
    public ResponseEntity<byte[]> receipt(@AuthenticationPrincipal CurrentUser current, @PathVariable Long id) {
        return BillingController.pdf(billingService.receiptForPatient(current.id(), id), id);
    }
}
