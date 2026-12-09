package uz.klinika.reception;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import uz.klinika.appointment.AppointmentResponse;
import uz.klinika.appointment.AppointmentQueryService;
import uz.klinika.appointment.AppointmentService;
import uz.klinika.security.CurrentUser;
import uz.klinika.user.AdminUserResponse;

import java.time.LocalDate;
import java.util.List;

/** Registratura: /api/reception/** manzillari faqat RECEPTIONIST va ADMIN uchun (SecurityConfig). */
@RestController
@RequestMapping("/api/reception")
@RequiredArgsConstructor
public class ReceptionController {

    private final ReceptionService receptionService;
    private final uz.klinika.user.AdminUserService adminUserService;
    private final AppointmentService appointmentService;
    private final AppointmentQueryService appointmentQueryService;
    private final uz.klinika.family.FamilyService familyService;

    @GetMapping("/patients")
    public List<AdminUserResponse> searchPatients(@RequestParam(required = false) String q) {
        return receptionService.searchPatients(q);
    }

    @PostMapping("/patients")
    @ResponseStatus(HttpStatus.CREATED)
    public AdminUserResponse createPatient(@Valid @RequestBody ReceptionPatientRequest req) {
        return receptionService.createPatient(req);
    }

    /** Bir kunlik qabullar. date berilmasa, bugun. */
    /** Parolini unutgan bemor: vaqtinchalik parol (faqat shu javobda ko'rinadi). */
    @PostMapping("/patients/{id}/temp-password")
    public uz.klinika.user.AdminUserService.TempPassword patientTempPassword(@PathVariable Long id) {
        return adminUserService.issuePatientTemporaryPassword(id);
    }

    // ---------- Oila a'zolari (bemor akkauntiga bog'langan, o'z logini yo'q) ----------

    @GetMapping("/patients/{id}/family")
    public List<uz.klinika.family.FamilyMemberResponse> family(@PathVariable Long id) {
        return familyService.listForStaff(id);
    }

    @PostMapping("/patients/{id}/family")
    @ResponseStatus(HttpStatus.CREATED)
    public uz.klinika.family.FamilyMemberResponse addFamily(@PathVariable Long id,
                                                            @Valid @RequestBody uz.klinika.family.FamilyMemberRequest req) {
        return familyService.createByStaff(id, req);
    }

    @PutMapping("/patients/{id}/family/{memberId}")
    public uz.klinika.family.FamilyMemberResponse updateFamily(@PathVariable Long id, @PathVariable Long memberId,
                                                               @Valid @RequestBody uz.klinika.family.FamilyMemberRequest req) {
        return familyService.updateByStaff(id, memberId, req);
    }

    @GetMapping("/appointments")
    public List<AppointmentResponse> day(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            @RequestParam(required = false) Long doctorId) {
        return appointmentQueryService.dayList(date, doctorId);
    }

    @PostMapping("/appointments")
    @ResponseStatus(HttpStatus.CREATED)
    public AppointmentResponse book(@AuthenticationPrincipal CurrentUser current,
                                    @Valid @RequestBody ReceptionBookRequest req) {
        return appointmentService.bookByStaff(current.id(), req.patientId(), req.familyMemberId(), req.doctorId(),
                req.serviceId(), req.startAt());
    }

    @PatchMapping("/appointments/{id}/cancel")
    public AppointmentResponse cancel(@PathVariable Long id) {
        return appointmentService.cancelByStaff(id);
    }
}
