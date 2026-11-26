package uz.klinika.catalog;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Admin: xizmatlar katalogi (/admin/services sahifasi). */
@RestController
@RequestMapping("/api/admin/service-catalog")
@RequiredArgsConstructor
public class ServiceCatalogController {

    private final ServiceCatalogService service;

    @GetMapping
    public List<CatalogDtos.Entry> list() {
        return service.list();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public CatalogDtos.Entry create(@Valid @RequestBody CatalogDtos.CreateRequest req) {
        return service.create(req);
    }

    @PutMapping("/{id}")
    public CatalogDtos.Entry update(@PathVariable Long id, @Valid @RequestBody CatalogDtos.UpdateRequest req) {
        return service.update(id, req);
    }

    @PutMapping("/{id}/doctors")
    public CatalogDtos.Entry setDoctors(@PathVariable Long id, @Valid @RequestBody CatalogDtos.DoctorsRequest req) {
        return service.setDoctors(id, req.doctorIds());
    }

    @PostMapping("/{id}/doctors/{doctorId}")
    @ResponseStatus(HttpStatus.CREATED)
    public ServiceResponse attachDoctor(@PathVariable Long id, @PathVariable Long doctorId) {
        return service.attachDoctor(id, doctorId);
    }

    @PatchMapping("/{id}/activate")
    public CatalogDtos.Entry activate(@PathVariable Long id) {
        return service.setActive(id, true);
    }

    @PatchMapping("/{id}/deactivate")
    public CatalogDtos.Entry deactivate(@PathVariable Long id) {
        return service.setActive(id, false);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        service.delete(id);
    }
}
