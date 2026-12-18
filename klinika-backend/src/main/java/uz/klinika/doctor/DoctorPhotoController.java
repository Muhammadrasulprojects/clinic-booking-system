package uz.klinika.doctor;

import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/** Shifokor rasmi (16.9): admin yuklaydi va o'chiradi, saytda hamma ko'radi. */
@RestController
@RequiredArgsConstructor
public class DoctorPhotoController {

    private final DoctorPhotoService photos;

    @PostMapping(value = "/api/admin/doctors/{id}/photo", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public DoctorResponse upload(@PathVariable Long id, @RequestParam("file") MultipartFile file) {
        return photos.upload(id, file);
    }

    @DeleteMapping("/api/admin/doctors/{id}/photo")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void remove(@PathVariable Long id) {
        photos.remove(id);
    }

    /** ?v= rasm xeshi bilan mos kelsa, bir yil keshlanadi (rasm almashsa, manzil o'zgaradi). */
    @GetMapping("/api/doctors/{id}/photo")
    public ResponseEntity<byte[]> photo(@PathVariable Long id, @RequestParam(required = false) String v) {
        DoctorPhotoService.Photo p = photos.load(id);
        String cache = p.version().equals(v) ? "public, max-age=31536000, immutable" : "public, max-age=300";
        return ResponseEntity.ok()
                .header(HttpHeaders.CACHE_CONTROL, cache)
                .header(HttpHeaders.ETAG, "\"" + p.version() + "\"")
                .contentType(MediaType.parseMediaType(p.contentType()))
                .body(p.data());
    }
}
