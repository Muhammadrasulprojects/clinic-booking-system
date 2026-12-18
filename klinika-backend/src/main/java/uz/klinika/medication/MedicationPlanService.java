package uz.klinika.medication;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import uz.klinika.appointment.Appointment;
import uz.klinika.common.BadRequestException;
import uz.klinika.common.NotFoundException;
import uz.klinika.notification.Notices;
import uz.klinika.record.MedicalRecord;
import uz.klinika.record.PrescriptionItem;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

/**
 * Dori ichish eslatmasi. Retsept saqlanganda jadval qayta quriladi; har 10 daqiqada ishlaydigan vazifa
 * vaqti kelgan dozalarni Telegram orqali yuboradi (email orqali emas: kuniga bir necha xat bezovta qiladi).
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class MedicationPlanService {

    /** Vazifa kechiksa ham shu oraliqdagi doza yuboriladi; undan eskisi tashlab ketiladi. */
    static final int LATE_MINUTES = 60;

    private final MedicationPlanRepository repository;
    private final JdbcTemplate jdbc;
    private final ApplicationEventPublisher events;
    private final Clock clock;

    /** Kuniga N mahal uchun ichish vaqtlari (08:00 dan 20:00 gacha teng taqsimlanadi). */
    static List<LocalTime> slots(int timesPerDay) {
        return switch (timesPerDay) {
            case 1 -> List.of(LocalTime.of(9, 0));
            case 2 -> List.of(LocalTime.of(8, 0), LocalTime.of(20, 0));
            case 3 -> List.of(LocalTime.of(8, 0), LocalTime.of(14, 0), LocalTime.of(20, 0));
            case 4 -> List.of(LocalTime.of(8, 0), LocalTime.of(12, 0), LocalTime.of(16, 0), LocalTime.of(20, 0));
            case 5 -> List.of(LocalTime.of(8, 0), LocalTime.of(11, 0), LocalTime.of(14, 0), LocalTime.of(17, 0),
                    LocalTime.of(20, 0));
            default -> List.of(LocalTime.of(8, 0), LocalTime.of(10, 0), LocalTime.of(12, 0), LocalTime.of(14, 0),
                    LocalTime.of(16, 0), LocalTime.of(18, 0));
        };
    }

    /** Retsept saqlanganda chaqiriladi (RecordService.save ichida, bitta tranzaksiyada). */
    @Transactional
    public void rebuild(MedicalRecord record, Appointment appointment) {
        repository.deleteByRecord(record.getId());
        LocalDate start = LocalDate.now(clock);
        for (PrescriptionItem item : record.getItems()) {
            if (item.getTimesPerDay() == null || item.getDays() == null) {
                continue;
            }
            MedicationPlan p = new MedicationPlan();
            p.setRecordId(record.getId());
            p.setAppointmentId(appointment.getId());
            p.setPatient(appointment.getPatient());
            p.setFamilyMember(appointment.getFamilyMember());
            p.setDrugName(item.getDrugName());
            p.setDosage(item.getDosage());
            p.setTimes(String.join(",", slots(item.getTimesPerDay()).stream().map(LocalTime::toString).toList()));
            p.setStartDate(start);
            p.setEndDate(start.plusDays(item.getDays() - 1L));
            repository.save(p);
        }
    }

    @Transactional(readOnly = true)
    public List<MedicationResponse> forPatient(Long patientId) {
        LocalDate today = LocalDate.now(clock);
        return repository.findForPatient(patientId, today.minusDays(3)).stream().map(this::withIntakes).toList();
    }

    @Transactional
    public MedicationResponse setEnabled(Long patientId, Long planId, boolean enabled) {
        MedicationPlan p = own(patientId, planId);
        p.setEnabled(enabled);
        return withIntakes(p);
    }

    /**
     * 16.10: "Ichdim" belgisi. Faqat jadvaldagi vaqt, davolash muddati ichida, bugun yoki kecha uchun
     * (o'tib ketgan kunlarni orqaga to'ldirib bo'lmaydi, kelajakni esa oldindan belgilab bo'lmaydi).
     */
    @Transactional
    public MedicationResponse markIntake(Long patientId, Long planId, LocalDate date, String time, boolean taken) {
        MedicationPlan p = own(patientId, planId);
        LocalDate today = LocalDate.now(clock);
        LocalTime slot;
        try {
            slot = LocalTime.parse(time);
        } catch (RuntimeException e) {
            throw new BadRequestException("Vaqt noto'g'ri");
        }
        if (!p.timeList().contains(slot)) throw new BadRequestException("Bu vaqt jadvalda yo'q");
        if (date.isAfter(today) || date.isBefore(today.minusDays(1))) {
            throw new BadRequestException("Faqat bugungi yoki kechagi dozani belgilash mumkin");
        }
        if (date.isBefore(p.getStartDate()) || date.isAfter(p.getEndDate())) {
            throw new BadRequestException("Bu kun davolash muddatiga kirmaydi");
        }
        if (taken) {
            jdbc.update("""
                    INSERT INTO medication_intakes (plan_id, intake_date, slot, taken_at) VALUES (?, ?, ?, ?)
                    ON CONFLICT (plan_id, intake_date, slot) DO NOTHING""",
                    planId, date, slot.toString(), LocalDateTime.now(clock));
        } else {
            jdbc.update("DELETE FROM medication_intakes WHERE plan_id = ? AND intake_date = ? AND slot = ?",
                    planId, date, slot.toString());
        }
        return withIntakes(p);
    }

    private MedicationPlan own(Long patientId, Long planId) {
        return repository.findById(planId)
                .filter(x -> x.getPatient().getId().equals(patientId))
                .orElseThrow(() -> new NotFoundException("Eslatma topilmadi"));
    }

    /** Bugun belgilangan vaqtlar va boshidan hozirgacha: nechta belgilangan / nechtasining vaqti kelgan. */
    private MedicationResponse withIntakes(MedicationPlan p) {
        LocalDateTime now = LocalDateTime.now(clock);
        LocalDate today = now.toLocalDate();
        List<String> takenToday = jdbc.queryForList(
                "SELECT slot FROM medication_intakes WHERE plan_id = ? AND intake_date = ? ORDER BY slot",
                String.class, p.getId(), today);
        Integer total = jdbc.queryForObject("SELECT count(*) FROM medication_intakes WHERE plan_id = ?",
                Integer.class, p.getId());
        int due = 0;
        LocalDate last = p.getEndDate().isBefore(today) ? p.getEndDate() : today;
        for (LocalDate d = p.getStartDate(); !d.isAfter(last); d = d.plusDays(1)) {
            for (LocalTime t : p.timeList()) {
                if (d.isBefore(today) || !t.isAfter(now.toLocalTime())) due++;
            }
        }
        return MedicationResponse.from(p, today, takenToday, total == null ? 0 : total, due);
    }

    /** Vaqti kelgan dozalar uchun eslatma yuboradi. Nechta yuborilganini qaytaradi. */
    @Transactional
    public int sendDue() {
        LocalDateTime now = LocalDateTime.now(clock);
        int sent = 0;
        for (MedicationPlan p : repository.findActive(now.toLocalDate())) {
            if (p.getPatient().getTelegramChatId() == null) {
                continue; // yuboradigan joy yo'q; Telegram ulansa, keyingi dozadan boshlanadi
            }
            for (LocalTime t : p.timeList()) {
                LocalDateTime slot = now.toLocalDate().atTime(t);
                boolean due = !slot.isAfter(now) && slot.isAfter(now.minusMinutes(LATE_MINUTES));
                boolean already = p.getLastSentAt() != null && !p.getLastSentAt().isBefore(slot);
                if (due && !already) {
                    p.setLastSentAt(slot);
                    events.publishEvent(Notices.medication(p.getPatient(),
                            p.getFamilyMember() == null ? null : p.getFamilyMember().getFullName(),
                            p.getDrugName(), p.getDosage(), t.toString(),
                            "mt:" + p.getId() + ":" + now.toLocalDate().format(java.time.format.DateTimeFormatter.BASIC_ISO_DATE)
                                    + ":" + t.toString().replace(":", "")));
                    sent++;
                }
            }
        }
        if (sent > 0) {
            log.info("Dori eslatmasi: {} ta yuborildi", sent);
        }
        return sent;
    }
}
