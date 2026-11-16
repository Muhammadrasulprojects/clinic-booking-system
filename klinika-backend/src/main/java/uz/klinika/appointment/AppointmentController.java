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
        return appointmentService.myAppointments(current.id(), scope, page, size);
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
        return appointmentService.doctorAppointments(current.id(), from, to);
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

    @PatchMapping("/api/doctor/appointments/{id}/note")
    public AppointmentResponse note(@AuthenticationPrincipal CurrentUser current, @PathVariable Long id,
                                    @Valid @RequestBody DoctorNoteRequest req) {
        return appointmentService.saveNote(current.id(), id, req);
    }

    /** Bemorning klinikadagi o'tkazilgan qabullari va shifokor izohlari. */
    @GetMapping("/api/doctor/patients/{patientId}/history")
    public List<AppointmentResponse> patientHistory(@AuthenticationPrincipal CurrentUser current,
                                                    @PathVariable Long patientId) {
        return appointmentService.patientHistory(current.id(), patientId);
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
        return appointmentService.adminSearch(date, doctorId, status, page, size);
    }
}
