package uz.klinika.crm;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import uz.klinika.security.CurrentUser;

import java.util.List;

/** CRM: registrator va admin uchun (/api/reception/** ikkala rolga ochiq). */
@RestController
@RequestMapping("/api/reception/crm")
@RequiredArgsConstructor
public class CrmController {

    private final CrmService service;

    @GetMapping("/summary")
    public CrmDtos.Summary summary(@RequestParam(defaultValue = "180") int lapsedDays) {
        return service.summary(clamp(lapsedDays));
    }

    @GetMapping("/segments/{key}")
    public List<CrmDtos.Row> segment(@PathVariable String key, @RequestParam(defaultValue = "180") int lapsedDays,
                                     @RequestParam(defaultValue = "false") boolean withDone) {
        return service.segment(key.toUpperCase(), clamp(lapsedDays), withDone);
    }

    @GetMapping("/patients/{patientId}/contacts")
    public List<CrmDtos.Contact> contacts(@PathVariable Long patientId) {
        return service.contacts(patientId);
    }

    @PostMapping("/contacts")
    @ResponseStatus(HttpStatus.CREATED)
    public CrmDtos.Contact log(@AuthenticationPrincipal CurrentUser current, @Valid @RequestBody CrmDtos.ContactRequest req) {
        return service.log(current.id(), req);
    }

    @PostMapping("/messages")
    @ResponseStatus(HttpStatus.CREATED)
    public CrmDtos.Contact message(@AuthenticationPrincipal CurrentUser current, @Valid @RequestBody CrmDtos.MessageRequest req) {
        return service.sendMessage(current.id(), req);
    }

    private static int clamp(int days) {
        return Math.max(30, Math.min(days, 1095));
    }
}
