package uz.klinika.catalog;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequiredArgsConstructor
public class MedicalServiceController {

    private final MedicalServiceService service;

    /** Ochiq: shifokor profilida ko'rsatiladigan xizmatlar va narxlar. */
    @GetMapping("/api/doctors/{doctorId}/services")
    public List<ServiceResponse> forDoctor(@PathVariable Long doctorId) {
        return service.activeForDoctor(doctorId);
    }

    @GetMapping("/api/admin/doctors/{doctorId}/services")
    public List<ServiceResponse> adminList(@PathVariable Long doctorId) {
        return service.allForDoctor(doctorId);
    }

    @PostMapping("/api/admin/doctors/{doctorId}/services")
    @ResponseStatus(HttpStatus.CREATED)
    public ServiceResponse create(@PathVariable Long doctorId, @Valid @RequestBody ServiceRequest req) {
        return service.create(doctorId, req);
    }

    @PutMapping("/api/admin/services/{id}")
    public ServiceResponse update(@PathVariable Long id, @Valid @RequestBody ServiceRequest req) {
        return service.update(id, req);
    }

    @PatchMapping("/api/admin/services/{id}/deactivate")
    public ServiceResponse deactivate(@PathVariable Long id) {
        return service.setActive(id, false);
    }

    @PatchMapping("/api/admin/services/{id}/activate")
    public ServiceResponse activate(@PathVariable Long id) {
        return service.setActive(id, true);
    }
}
