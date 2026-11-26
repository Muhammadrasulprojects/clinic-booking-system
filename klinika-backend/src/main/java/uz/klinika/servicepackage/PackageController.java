package uz.klinika.servicepackage;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import uz.klinika.billing.InvoiceResponse;
import uz.klinika.security.CurrentUser;

import java.util.List;

@RestController
@RequiredArgsConstructor
public class PackageController {

    public record RefundBody(@Size(max = 200) String reason) {
    }

    public record ApplyBody(@NotNull Long patientPackageId) {
    }

    private final PackageService service;

    // ---------- Admin: katalog ----------

    @GetMapping("/api/admin/packages")
    public List<PackageDtos.Catalog> adminCatalog() {
        return service.catalog(false);
    }

    @PostMapping("/api/admin/packages")
    @ResponseStatus(HttpStatus.CREATED)
    public PackageDtos.Catalog create(@Valid @RequestBody PackageDtos.SaveRequest req) {
        return service.save(null, req);
    }

    @PutMapping("/api/admin/packages/{id}")
    public PackageDtos.Catalog update(@PathVariable Long id, @Valid @RequestBody PackageDtos.SaveRequest req) {
        return service.save(id, req);
    }

    // ---------- Registratura ----------

    @GetMapping("/api/reception/packages")
    public List<PackageDtos.Catalog> catalog() {
        return service.catalog(true);
    }

    @PostMapping("/api/reception/packages/sell")
    @ResponseStatus(HttpStatus.CREATED)
    public PackageDtos.Owned sell(@AuthenticationPrincipal CurrentUser current, @Valid @RequestBody PackageDtos.SellRequest req) {
        return service.sell(current.id(), req);
    }

    @GetMapping("/api/reception/patients/{patientId}/packages")
    public List<PackageDtos.Owned> ofPatient(@PathVariable Long patientId) {
        return service.forPatient(patientId);
    }

    @PostMapping("/api/reception/patient-packages/{id}/refund")
    public PackageDtos.RefundResult refund(@AuthenticationPrincipal CurrentUser current, @PathVariable Long id,
                                           @Valid @RequestBody RefundBody body) {
        return service.refund(current.id(), id, body.reason());
    }

    @GetMapping("/api/reception/invoices/{invoiceId}/packages")
    public List<PackageDtos.Owned> applicable(@PathVariable Long invoiceId) {
        return service.applicableTo(invoiceId);
    }

    @PostMapping("/api/reception/invoices/{invoiceId}/package")
    public InvoiceResponse apply(@AuthenticationPrincipal CurrentUser current, @PathVariable Long invoiceId,
                                 @Valid @RequestBody ApplyBody body) {
        return service.apply(current.id(), invoiceId, body.patientPackageId());
    }

    @PostMapping("/api/reception/invoices/{invoiceId}/package/release")
    public InvoiceResponse release(@AuthenticationPrincipal CurrentUser current, @PathVariable Long invoiceId) {
        return service.release(current.id(), invoiceId);
    }

    // ---------- Bemor ----------

    @GetMapping("/api/appointments/my-packages")
    public List<PackageDtos.Owned> mine(@AuthenticationPrincipal CurrentUser current) {
        return service.forPatient(current.id());
    }
}
