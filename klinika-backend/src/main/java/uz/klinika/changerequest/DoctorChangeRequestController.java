package uz.klinika.changerequest;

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
import uz.klinika.schedule.ScheduleRequest;
import uz.klinika.security.CurrentUser;
import uz.klinika.timeoff.TimeOffRequest;

import java.util.List;

/** Shifokor jadval/ta'til o'zgartirish so'rovlarini yuboradi (admin tasdiqlaydi). */
@RestController
@RequestMapping("/api/doctor/requests")
@RequiredArgsConstructor
public class DoctorChangeRequestController {

    private final ChangeRequestService service;

    @GetMapping
    public List<ChangeRequestDtos.Response> mine(@AuthenticationPrincipal CurrentUser current) {
        return service.mine(current.id());
    }

    @PostMapping("/schedule")
    @ResponseStatus(HttpStatus.CREATED)
    public ChangeRequestDtos.Response schedule(@AuthenticationPrincipal CurrentUser current,
                                               @Valid @RequestBody ScheduleRequest req) {
        return service.submitSchedule(current.id(), req);
    }

    @PostMapping("/time-off")
    @ResponseStatus(HttpStatus.CREATED)
    public ChangeRequestDtos.Response timeOff(@AuthenticationPrincipal CurrentUser current,
                                              @Valid @RequestBody TimeOffRequest req) {
        return service.submitTimeOff(current.id(), req);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void cancel(@AuthenticationPrincipal CurrentUser current, @PathVariable Long id) {
        service.cancel(current.id(), id);
    }
}
