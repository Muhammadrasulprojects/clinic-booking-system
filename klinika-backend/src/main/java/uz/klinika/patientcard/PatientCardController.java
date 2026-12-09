package uz.klinika.patientcard;

import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import uz.klinika.reception.ReceptionService;
import uz.klinika.user.AdminUserResponse;

import java.util.List;

/** Bemorlar va ularning kartasi: /api/staff/** faqat xodimlar uchun (SecurityConfig). */
@RestController
@RequestMapping("/api/staff/patients")
@RequiredArgsConstructor
public class PatientCardController {

    private final PatientCardService cardService;
    private final ReceptionService receptionService;

    /** Ism, telefon yoki email bo'yicha (kamida 2 harf). */
    @GetMapping
    public List<AdminUserResponse> search(@RequestParam(required = false) String q) {
        return receptionService.searchPatients(q);
    }

    @GetMapping("/{id}/card")
    public PatientCard card(@PathVariable Long id, @RequestParam(required = false) Long memberId) {
        return cardService.card(id, memberId);
    }
}
