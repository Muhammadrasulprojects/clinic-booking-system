package uz.klinika.doctor;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import uz.klinika.audit.AuditAction;
import uz.klinika.audit.AuditService;
import uz.klinika.schedule.ScheduleRequest;
import uz.klinika.schedule.ScheduleService;
import uz.klinika.schedule.WorkingHoursDto;
import uz.klinika.timeoff.TimeOffRequest;
import uz.klinika.timeoff.TimeOffResponse;
import uz.klinika.timeoff.TimeOffService;

import java.util.List;

/** Admin istalgan shifokorning ish jadvali va ta'tillarini boshqaradi. */
@RestController
@RequestMapping("/api/admin/doctors/{doctorId}")
@RequiredArgsConstructor
public class AdminDoctorScheduleController {

    private final ScheduleService scheduleService;
    private final TimeOffService timeOffService;
    private final AuditService auditService;

    @GetMapping("/schedule")
    public List<WorkingHoursDto> schedule(@PathVariable Long doctorId) {
        return scheduleService.getForDoctor(doctorId);
    }

    @PutMapping("/schedule")
    public List<WorkingHoursDto> replaceSchedule(@PathVariable Long doctorId, @Valid @RequestBody ScheduleRequest req) {
        List<WorkingHoursDto> saved = scheduleService.replaceForDoctor(doctorId, req);
        auditService.log(AuditAction.SCHEDULE_CHANGED, "doctor", doctorId, null);
        return saved;
    }

    @GetMapping("/time-off")
    public List<TimeOffResponse> timeOff(@PathVariable Long doctorId) {
        return timeOffService.upcomingForDoctor(doctorId);
    }

    @PostMapping("/time-off")
    @ResponseStatus(HttpStatus.CREATED)
    public TimeOffResponse addTimeOff(@PathVariable Long doctorId, @Valid @RequestBody TimeOffRequest req) {
        TimeOffResponse created = timeOffService.createForDoctor(doctorId, req);
        auditService.log(AuditAction.TIME_OFF_ADDED, "doctor", doctorId, req.startDate() + " - " + req.endDate());
        return created;
    }

    @DeleteMapping("/time-off/{timeOffId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void removeTimeOff(@PathVariable Long doctorId, @PathVariable Long timeOffId) {
        timeOffService.deleteForDoctor(doctorId, timeOffId);
        auditService.log(AuditAction.TIME_OFF_REMOVED, "doctor", doctorId, null);
    }
}
