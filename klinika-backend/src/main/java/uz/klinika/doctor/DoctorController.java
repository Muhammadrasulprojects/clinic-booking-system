package uz.klinika.doctor;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import uz.klinika.common.PageResponse;
import uz.klinika.schedule.SlotResponse;
import uz.klinika.schedule.SlotService;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequiredArgsConstructor
public class DoctorController {

    private final DoctorService doctorService;
    private final SlotService slotService;

    // ---------- Ochiq (mehmonlar uchun ham) ----------

    @GetMapping("/api/doctors")
    public PageResponse<DoctorResponse> list(@RequestParam(required = false) Long specialtyId,
                                             @RequestParam(required = false) String q,
                                             @RequestParam(defaultValue = "0") int page,
                                             @RequestParam(defaultValue = "12") int size) {
        return doctorService.search(specialtyId, q, true, page, size);
    }

    @GetMapping("/api/doctors/{id}")
    public DoctorResponse profile(@PathVariable Long id) {
        return doctorService.getPublicProfile(id);
    }

    /** Masalan: GET /api/doctors/1/slots?date=2026-11-12&serviceId=3 (xizmat davomiyligiga qarab) */
    @GetMapping("/api/doctors/{id}/slots")
    public List<SlotResponse> slots(@PathVariable Long id,
                                    @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
                                    @RequestParam(required = false) Long serviceId) {
        return slotService.availableSlots(id, date, serviceId);
    }

    // ---------- Admin ----------

    @GetMapping("/api/admin/doctors")
    public PageResponse<DoctorResponse> adminList(@RequestParam(required = false) Long specialtyId,
                                                  @RequestParam(required = false) String q,
                                                  @RequestParam(defaultValue = "0") int page,
                                                  @RequestParam(defaultValue = "20") int size) {
        return doctorService.search(specialtyId, q, false, page, size);
    }

    @PostMapping("/api/admin/doctors")
    @ResponseStatus(HttpStatus.CREATED)
    public DoctorResponse create(@Valid @RequestBody CreateDoctorRequest req) {
        return doctorService.create(req);
    }

    @PutMapping("/api/admin/doctors/{id}")
    public DoctorResponse update(@PathVariable Long id, @Valid @RequestBody UpdateDoctorRequest req) {
        return doctorService.update(id, req);
    }

    @DeleteMapping("/api/admin/doctors/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        doctorService.deactivate(id);
    }
}
