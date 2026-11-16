package uz.klinika.timeoff;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import uz.klinika.security.CurrentUser;

import java.util.List;

/** Shifokor o'zining ta'til va dam olish kunlarini boshqaradi. */
@RestController
@RequestMapping("/api/doctor/time-off")
@RequiredArgsConstructor
public class TimeOffController {

    private final TimeOffService timeOffService;

    @GetMapping
    public List<TimeOffResponse> list(@AuthenticationPrincipal CurrentUser current) {
        return timeOffService.upcomingForDoctorUser(current.id());
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public TimeOffResponse create(@AuthenticationPrincipal CurrentUser current, @Valid @RequestBody TimeOffRequest req) {
        return timeOffService.create(current.id(), req);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@AuthenticationPrincipal CurrentUser current, @PathVariable Long id) {
        timeOffService.delete(current.id(), id);
    }
}
