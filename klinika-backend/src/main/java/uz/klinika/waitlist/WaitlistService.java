package uz.klinika.waitlist;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import uz.klinika.common.BadRequestException;
import uz.klinika.common.ConflictException;
import uz.klinika.common.NotFoundException;
import uz.klinika.config.AppProperties;
import uz.klinika.doctor.Doctor;
import uz.klinika.doctor.DoctorRepository;
import uz.klinika.notification.WaitlistNoticeEvent;
import uz.klinika.schedule.SlotService;
import uz.klinika.schedule.WorkingHoursRepository;
import uz.klinika.timeoff.TimeOffRepository;
import uz.klinika.user.User;
import uz.klinika.user.UserRepository;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Kutish ro'yxati. Shifokorning kuni to'liq band bo'lsa, bemor kutishga yoziladi.
 * Shu kunda qabul bekor qilinsa, kutayotganlarning barchasiga xabar ketadi va kim birinchi ulgursa, o'sha yoziladi.
 * Vaqtni bitta bemorga "ushlab turish" qilinmagan: u javob bermasa, vaqt bekor ketgan bo'lardi.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class WaitlistService {

    /** Bitta bemorga shu kun bo'yicha qayta xabar yuborishdan oldin kamida shuncha daqiqa o'tishi kerak. */
    private static final int RENOTIFY_MINUTES = 30;
    private static final int MAX_ACTIVE = 10;

    private final WaitlistRepository waitlistRepository;
    private final DoctorRepository doctorRepository;
    private final UserRepository userRepository;
    private final WorkingHoursRepository workingHoursRepository;
    private final TimeOffRepository timeOffRepository;
    private final SlotService slotService;
    private final ApplicationEventPublisher events;
    private final AppProperties props;
    private final Clock clock;

    @Transactional(readOnly = true)
    public List<WaitlistResponse> mine(Long patientId) {
        return waitlistRepository.findActiveForPatient(patientId, LocalDate.now(clock)).stream()
                .map(WaitlistResponse::from).toList();
    }

    @Transactional
    public WaitlistResponse join(Long patientId, WaitlistRequest req) {
        Doctor doctor = doctorRepository.findWithDetailsById(req.doctorId())
                .filter(Doctor::isActive)
                .orElseThrow(() -> new NotFoundException("Shifokor topilmadi"));
        LocalDate today = LocalDate.now(clock);
        LocalDate date = req.date();

        if (date.isBefore(today) || date.isAfter(today.plusDays(props.booking().maxDaysAhead()))) {
            throw new BadRequestException("Bu sanaga kutishga yozilib bo'lmaydi");
        }
        boolean works = workingHoursRepository.findByDoctorIdAndDayOfWeek(doctor.getId(), date.getDayOfWeek()).isPresent()
                && !timeOffRepository.isOff(doctor.getId(), date);
        if (!works) {
            throw new BadRequestException("Shifokor bu kuni ishlamaydi");
        }
        if (!slotService.availableSlots(doctor.getId(), date, null).isEmpty()) {
            throw new BadRequestException("Bu kunda bo'sh vaqt bor, to'g'ridan-to'g'ri yozilishingiz mumkin");
        }
        if (waitlistRepository.findByPatientIdAndDoctorIdAndWantedDateAndStatus(
                patientId, doctor.getId(), date, WaitlistStatus.ACTIVE).isPresent()) {
            throw new ConflictException("Siz bu kunga allaqachon kutish ro'yxatidasiz");
        }
        if (waitlistRepository.findActiveForPatient(patientId, today).size() >= MAX_ACTIVE) {
            throw new BadRequestException("Bir vaqtda ko'pi bilan " + MAX_ACTIVE + " ta kutishga yozilish mumkin");
        }
        User patient = userRepository.getReferenceById(patientId);
        return WaitlistResponse.from(waitlistRepository.save(new WaitlistEntry(patient, doctor, date)));
    }

    @Transactional
    public void leave(Long patientId, Long entryId) {
        WaitlistEntry entry = waitlistRepository.findById(entryId)
                .filter(w -> w.getPatient().getId().equals(patientId))
                .orElseThrow(() -> new NotFoundException("Kutish yozuvi topilmadi"));
        entry.setStatus(WaitlistStatus.CANCELLED);
    }

    /** Bemor shu shifokorga shu kunga yozilib oldi: endi kutishi shart emas. Qabul yaratish bilan bitta tranzaksiyada. */
    @Transactional
    public void fulfil(Long patientId, Long doctorId, LocalDate date) {
        waitlistRepository.findByPatientIdAndDoctorIdAndWantedDateAndStatus(patientId, doctorId, date, WaitlistStatus.ACTIVE)
                .ifPresent(w -> w.setStatus(WaitlistStatus.FULFILLED));
    }

    /** Vaqt bo'shaganda chaqiriladi (WaitlistListener, alohida oqimda). */
    @Transactional
    public void notifyFreed(Long doctorId, LocalDate date) {
        LocalDateTime now = LocalDateTime.now(clock);
        if (date.isBefore(now.toLocalDate())) return;
        // Bo'shagan vaqt allaqachon o'tib ketgan bo'lishi mumkin (masalan, bugungi ertalabki qabul kechqurun bekor qilindi)
        if (slotService.availableSlots(doctorId, date, null).isEmpty()) return;

        int sent = 0;
        for (WaitlistEntry w : waitlistRepository.findWaiting(doctorId, date)) {
            if (w.getNotifiedAt() != null && w.getNotifiedAt().isAfter(now.minusMinutes(RENOTIFY_MINUTES))) {
                continue;
            }
            w.setNotifiedAt(now);
            User p = w.getPatient();
            events.publishEvent(new WaitlistNoticeEvent(p.getEmail(), p.getTelegramChatId(), p.getLang(),
                    p.getFullName(), doctorId, w.getDoctor().getUser().getFullName(), date));
            sent++;
        }
        if (sent > 0) {
            log.info("Kutish ro'yxati: {} ta bemorga xabar navbatga qo'yildi (shifokor {}, {})", sent, doctorId, date);
        }
    }
}
