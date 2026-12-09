package uz.klinika.stock;

import uz.klinika.common.World;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import uz.klinika.security.CurrentUser;

import java.util.List;

/**
 * Ombor: /api/stock/**. O'qish va berish (dispense) — registrator, shifokor, admin.
 * Katalog, kirim, hisobdan chiqarish va inventarizatsiya — faqat admin va registrator.
 */
@RestController
@RequestMapping("/api/stock")
@RequiredArgsConstructor
public class StockController {

    /** Demo dunyoda ombor faqat ko'rish uchun: haqiqiy dori qoldig'i o'zgarmasin. */
    static final String DEMO_READ_ONLY = "Demo rejimda ombor faqat ko'rish uchun: haqiqiy dori qoldig'i o'zgarmaydi";

    private final StockService stockService;
    private final World world;
    private final PrescriptionDispenseService dispenseService;

    @GetMapping("/items")
    public List<StockResponses.Item> items(@RequestParam(defaultValue = "true") boolean onlyActive) {
        return stockService.items(onlyActive);
    }

    @GetMapping("/alerts")
    public StockResponses.Alerts alerts() {
        return stockService.alerts();
    }

    @GetMapping("/items/{id}/batches")
    public List<StockResponses.Batch> batches(@PathVariable Long id) {
        return stockService.batches(id);
    }

    @GetMapping("/movements")
    public List<StockResponses.Movement> movements(@RequestParam(required = false) Long itemId,
                                                   @RequestParam(defaultValue = "50") int limit) {
        return stockService.movements(itemId, limit);
    }

    @PostMapping("/items")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('ADMIN','RECEPTIONIST','WAREHOUSE')")
    public StockResponses.Item create(@Valid @RequestBody StockRequests.ItemRequest req) {
        world.denyDemo(DEMO_READ_ONLY);
        return stockService.saveItem(null, req);
    }

    @PutMapping("/items/{id}")
    @PreAuthorize("hasAnyRole('ADMIN','RECEPTIONIST','WAREHOUSE')")
    public StockResponses.Item update(@PathVariable Long id, @Valid @RequestBody StockRequests.ItemRequest req) {
        world.denyDemo(DEMO_READ_ONLY);
        return stockService.saveItem(id, req);
    }

    @PostMapping("/items/{id}/receipts")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('ADMIN','RECEPTIONIST','WAREHOUSE')")
    public StockResponses.Item receive(@AuthenticationPrincipal CurrentUser current, @PathVariable Long id,
                                       @Valid @RequestBody StockRequests.ReceiptRequest req) {
        world.denyDemo(DEMO_READ_ONLY);
        return stockService.receive(current.id(), id, req);
    }

    /** Retseptda ombor dorisi bor, lekin hali berilmagan qabullar. */
    @GetMapping("/pending")
    @PreAuthorize("hasAnyRole('ADMIN','RECEPTIONIST','WAREHOUSE')")
    public List<StockResponses.Pending> pending() {
        return dispenseService.pending();
    }

    /** Qabul retseptidagi barcha dorilarni bir bosishda berish. Yetmaydigani navbatda qoladi. */
    @PostMapping("/pending/{appointmentId}/dispense")
    @PreAuthorize("hasAnyRole('ADMIN','RECEPTIONIST','WAREHOUSE')")
    public StockResponses.Pending dispenseAppointment(@AuthenticationPrincipal CurrentUser current,
                                                      @PathVariable Long appointmentId) {
        world.denyDemo(DEMO_READ_ONLY);
        return dispenseService.dispenseAppointment(current.id(), appointmentId);
    }

    @GetMapping("/reorder")
    @PreAuthorize("hasAnyRole('ADMIN','RECEPTIONIST','WAREHOUSE')")
    public List<StockResponses.Reorder> reorder() {
        return stockService.reorder();
    }

    @PostMapping("/dispense")
    public StockResponses.Item dispense(@AuthenticationPrincipal CurrentUser current,
                                        @Valid @RequestBody StockRequests.DispenseRequest req) {
        world.denyDemo(DEMO_READ_ONLY);
        return stockService.dispense(current.id(), req);
    }

    @PostMapping("/batches/{id}/write-off")
    @PreAuthorize("hasAnyRole('ADMIN','RECEPTIONIST','WAREHOUSE')")
    public StockResponses.Batch writeOff(@AuthenticationPrincipal CurrentUser current, @PathVariable Long id,
                                         @Valid @RequestBody StockRequests.WriteOffRequest req) {
        world.denyDemo(DEMO_READ_ONLY);
        return stockService.writeOff(current.id(), id, req);
    }

    @PostMapping("/batches/{id}/adjust")
    @PreAuthorize("hasAnyRole('ADMIN','RECEPTIONIST','WAREHOUSE')")
    public StockResponses.Batch adjust(@AuthenticationPrincipal CurrentUser current, @PathVariable Long id,
                                       @Valid @RequestBody StockRequests.AdjustRequest req) {
        world.denyDemo(DEMO_READ_ONLY);
        return stockService.adjust(current.id(), id, req);
    }
}
