package uz.klinika.promo;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import uz.klinika.billing.BillingService;
import uz.klinika.billing.InvoiceResponse;
import uz.klinika.security.CurrentUser;

import java.util.List;

@RestController
@RequiredArgsConstructor
public class PromoController {

    private final PromoService service;
    private final BillingService billingService;

    @GetMapping("/api/admin/promos")
    public List<PromoDtos.Promo> list() {
        return service.list();
    }

    @PostMapping("/api/admin/promos")
    @ResponseStatus(HttpStatus.CREATED)
    public List<PromoDtos.Promo> create(@Valid @RequestBody PromoDtos.SaveRequest req) {
        service.save(null, req);
        return service.list();
    }

    @PutMapping("/api/admin/promos/{id}")
    public List<PromoDtos.Promo> update(@PathVariable Long id, @Valid @RequestBody PromoDtos.SaveRequest req) {
        service.save(id, req);
        return service.list();
    }

    @PostMapping("/api/reception/invoices/{invoiceId}/promo")
    public InvoiceResponse apply(@PathVariable Long invoiceId, @Valid @RequestBody PromoDtos.ApplyRequest req) {
        service.apply(invoiceId, req.code());
        return billingService.get(invoiceId);
    }

    @DeleteMapping("/api/reception/invoices/{invoiceId}/promo")
    public InvoiceResponse remove(@PathVariable Long invoiceId) {
        service.remove(invoiceId);
        return billingService.get(invoiceId);
    }

    /** Bemor: o'zining taklif kodi, taklif qilganlar soni va shaxsiy kuponlari. */
    @GetMapping("/api/appointments/invite")
    public PromoDtos.Invite invite(@AuthenticationPrincipal CurrentUser current) {
        return service.invite(current.id());
    }
}
