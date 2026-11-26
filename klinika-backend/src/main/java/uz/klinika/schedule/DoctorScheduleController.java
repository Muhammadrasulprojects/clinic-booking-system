package uz.klinika.schedule;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import uz.klinika.security.CurrentUser;

import java.util.List;

/** Shifokor o'z ish jadvalini faqat ko'radi. O'zgartirish: /api/doctor/requests orqali admin tasdiqlaydi. */
@RestController
@RequestMapping("/api/doctor/schedule")
@RequiredArgsConstructor
public class DoctorScheduleController {

    private final ScheduleService scheduleService;

    @GetMapping
    public List<WorkingHoursDto> get(@AuthenticationPrincipal CurrentUser current) {
        return scheduleService.getForDoctorUser(current.id());
    }
}
