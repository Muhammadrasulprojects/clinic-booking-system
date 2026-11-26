package uz.klinika.appointment;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import uz.klinika.common.PageResponse;
import uz.klinika.security.CurrentUser;

import java.time.LocalDate;
import java.util.List;

/**
 * Qabullar bilan ishlash. Rollar SecurityConfig'da manzil bo'yicha tekshiriladi:
 * /api/appointments/** - PATIENT, /api/doctor/** - DOCTOR, /api/admin/** - ADMIN.
 */
@RestController
@RequiredArgsConstructor
public class AppointmentController {

    private final AppointmentService appointmentService;
    private final AppointmentQueryService appointmentQueryService;

    // ---------- Bemor ----------

    @PostMapping("/api/appointments")
    @ResponseStatus(HttpStatus.CREATED)
    public AppointmentResponse book(@AuthenticationPrincipal CurrentUser current,
                                    @Valid @RequestBody BookAppointmentRequest req) {
        return appointmentService.book(current.id(), req);
    }

    @GetMapping("/api/appointments/my")
    public PageResponse<AppointmentResponse> my(@AuthenticationPrincipal CurrentUser current,
                                                @RequestParam(defaultValue = "upcoming") String scope,
                                                @RequestParam(defaultValue = "0") int page,
                                                @RequestParam(defaultValue = "10") int size) {
        return appointmentQueryService.myAppointments(current.id(), scope, page, size);
    }

    @PatchMapping("/api/appointments/{id}/cancel")
    public AppointmentResponse cancel(@AuthenticationPrincipal CurrentUser current, @PathVariable Long id) {
        return appointmentService.cancelByPatient(current.id(), id);
    }

    @PatchMapping("/api/appointments/{id}/reschedule")
    public AppointmentResponse reschedule(@AuthenticationPrincipal CurrentUser current, @PathVariable Long id,
                                          @Valid @RequestBody RescheduleRequest req) {
        return appointmentService.reschedule(current.id(), id, req);
    }

    // ---------- Shifokor ----------

    /** Bugungi: parametrsiz. Haftalik: ?from=2026-11-09&to=2026-11-15 */
    @GetMapping("/api/doctor/appointments")
    public List<AppointmentResponse> doctorList(
            @AuthenticationPrincipal CurrentUser current,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return appointmentQueryService.doctorAppointments(current.id(), from, to);
    }

    /** Barcha qabullar tarixi: /api/doctor/appointments/history?status=COMPLETED&q=ali&from=...&page=0 */
    @GetMapping("/api/doctor/appointments/history")
    public PageResponse<AppointmentResponse> doctorHistory(
            @AuthenticationPrincipal CurrentUser current,
            @RequestParam(required = false) AppointmentStatus status,
            @RequestParam(required = false) String q,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return appointmentQueryService.doctorHistory(current.id(), status, q, from, to, page, size);
    }

    @PatchMapping("/api/doctor/appointments/{id}/confirm")
    public AppointmentResponse confirm(@AuthenticationPrincipal CurrentUser current, @PathVariable Long id) {
        return appointmentService.confirm(current.id(), id);
    }

    @PatchMapping("/api/doctor/appointments/{id}/complete")
    public AppointmentResponse complete(@AuthenticationPrincipal CurrentUser current, @PathVariable Long id) {
        return appointmentService.complete(current.id(), id);
    }

    @PatchMapping("/api/doctor/appointments/{id}/no-show")
    public AppointmentResponse noShow(@AuthenticationPrincipal CurrentUser current, @PathVariable Long id) {
        return appointmentService.markNoShow(current.id(), id);
    }

    // ---------- Admin ----------

    /** Masalan: /api/admin/appointments?date=2026-11-12&doctorId=1&status=PENDING&page=0 */
    @GetMapping("/api/admin/appointments")
    public PageResponse<AppointmentResponse> adminList(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            @RequestParam(required = false) Long doctorId,
            @RequestParam(required = false) AppointmentStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return appointmentQueryService.adminSearch(date, doctorId, status, page, size);
    }
}
