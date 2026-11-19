package uz.klinika.review;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import uz.klinika.common.PageResponse;
import uz.klinika.security.CurrentUser;

@RestController
@RequiredArgsConstructor
public class ReviewController {

    private final ReviewService reviewService;

    /** Bemor: o'tkazilgan qabulga baho (manzil /api/appointments/** bo'lgani uchun faqat PATIENT). */
    @PostMapping("/api/appointments/{id}/review")
    @ResponseStatus(HttpStatus.CREATED)
    public ReviewResponse create(@AuthenticationPrincipal CurrentUser current, @PathVariable Long id,
                                 @Valid @RequestBody ReviewRequest req) {
        return reviewService.create(current.id(), id, req);
    }

    @DeleteMapping("/api/admin/reviews/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        reviewService.delete(id);
    }

    /** Ochiq: shifokor profilidagi izohlar. */
    @GetMapping("/api/doctors/{id}/reviews")
    public PageResponse<ReviewResponse> forDoctor(@PathVariable Long id,
                                                  @RequestParam(defaultValue = "0") int page,
                                                  @RequestParam(defaultValue = "5") int size) {
        return reviewService.forDoctor(id, page, size);
    }
}
