package uz.klinika.appointment;

import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import uz.klinika.common.World;
import uz.klinika.audit.AuditAction;
import uz.klinika.audit.AuditService;
import uz.klinika.catalog.MedicalService;
import uz.klinika.common.BadRequestException;
import uz.klinika.common.ConflictException;
import uz.klinika.common.NotFoundException;
import uz.klinika.config.AppProperties;
import uz.klinika.doctor.Doctor;
import uz.klinika.doctor.DoctorRepository;
import uz.klinika.family.FamilyMember;
import uz.klinika.family.FamilyService;
import uz.klinika.notification.AppointmentMailEvent;
import uz.klinika.notification.MailType;
import uz.klinika.queue.QueueChangedEvent;
import uz.klinika.schedule.SlotService;
import uz.klinika.user.Role;
import uz.klinika.waitlist.SlotFreedEvent;
import uz.klinika.waitlist.WaitlistService;
import uz.klinika.user.User;
import uz.klinika.user.UserRepository;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;

@Service
@RequiredArgsConstructor
public class AppointmentService {

    /** V1__init.sql dagi EXCLUDE cheklovining nomi. */
    private static final String OVERLAP_CONSTRAINT = "no_overlapping_appointments";
    private static final long NEW_APPOINTMENT = 0L;

    private final AppointmentRepository appointmentRepository;
    private final uz.klinika.telegram.StaffAlerts staffAlerts;
    private final World world;
    private final DoctorRepository doctorRepository;
    private final UserRepository userRepository;
    private final SlotService slotService;
    private final FamilyService familyService;
    private final WaitlistService waitlistService;
    private final AuditService auditService;
    private final ApplicationEventPublisher events;
    private final AppProperties props;
    private final Clock clock;

    // ===================== BEMOR =====================

    @Transactional
    public AppointmentResponse book(Long patientId, BookAppointmentRequest req) {
        User patient = userRepository.findById(patientId)
                .orElseThrow(() -> new NotFoundException("Foydalanuvchi topilmadi"));
        // Oila a'zosi faqat o'z ro'yxatidan: boshqa birovning a'zosi id'si yuborilsa "topilmadi"
        FamilyMember member = req.familyMemberId() == null ? null
                : familyService.getOwned(patientId, req.familyMemberId());
        return AppointmentResponse.from(create(patient, member, req.doctorId(), req.serviceId(), req.startAt(), null));
    }

    /**
     * Yangi qabul yaratishning yagona yo'li: bemor o'zi yozilsa ham, registrator yozsa ham shu yerdan o'tadi,
     * shuning uchun barcha qoidalar (ish vaqti, ta'til, kesishmaslik) ikkala holatda bir xil ishlaydi.
     * staffId != null bo'lsa, qabulni klinika xodimi yozgan: u darhol tasdiqlangan hisoblanadi.
     */
    private Appointment create(User patient, FamilyMember member, Long doctorId, Long serviceId,
                               LocalDateTime startAt, Long staffId) {
        Doctor doctor = doctorRepository.findWithDetailsById(doctorId)
                .filter(Doctor::isActive)
                .orElseThrow(() -> new NotFoundException("Shifokor topilmadi"));
        // Demo va haqiqiy dunyo aralashmaydi: demo bemor faqat demo shifokorga, haqiqiy bemor faqat haqiqiysiga
        if (doctor.getUser().isDemo() != patient.isDemo()) {
            throw new NotFoundException("Shifokor topilmadi");
        }
        MedicalService service = slotService.resolveService(doctor, serviceId);
        if (service != null && !service.isActive()) {
            throw new BadRequestException("Bu xizmat hozir ko'rsatilmaydi");
        }
        int duration = service != null ? service.getDurationMinutes() : doctor.getSlotMinutes();

        long memberId = member == null ? 0L : member.getId();
        LocalDateTime end = validateSlot(doctor, startAt, duration, patient.getId(), memberId, NEW_APPOINTMENT);
        Appointment appointment = new Appointment(patient, doctor, startAt, end);
        appointment.setFamilyMember(member);
        if (service != null) {
            appointment.setService(service);
            appointment.setServiceName(service.getName());
            appointment.setPrice(service.getPrice());
        }
        if (staffId != null) {
            appointment.setBookedBy(staffId);
            appointment.setStatus(AppointmentStatus.CONFIRMED);
        }
        markReminderIfSoon(appointment);
        saveGuarded(appointment);
        waitlistService.fulfil(patient.getId(), doctor.getId(), startAt.toLocalDate());
        // Xodim yozgan qabul allaqachon tasdiqlangan: bemorga "tasdiqlandi" xati ketadi
        MailType mail = staffId != null ? MailType.CONFIRMED : MailType.BOOKED;
        events.publishEvent(AppointmentMailEvent.of(mail, appointment));
        // Shifokor Telegram'ni ulagan bo'lsa, yangi qabulni darhol biladi (16.6)
        String when = appointment.getStartAt().toLocalDate() + " " + appointment.getStartAt().toLocalTime();
        String who = appointment.getPersonName();
        staffAlerts.user(doctor.getUser(), "🗓 Yangi qabul: " + who + ", " + when,
                "🗓 Новая запись: " + who + ", " + when, "🗓 New appointment: " + who + ", " + when);
        return appointment;
    }

    /**
     * Qabulni boshqa vaqtga ko'chirish. Yangi qabul yaratilmaydi, mavjud yozuvning vaqti o'zgaradi.
     * Hammasi bitta tranzaksiyada: yangi vaqt band bo'lib chiqsa, eski vaqt saqlanib qoladi.
     */
    @Transactional
    public AppointmentResponse reschedule(Long patientId, Long appointmentId, RescheduleRequest req) {
        Appointment a = loadForPatient(patientId, appointmentId);
        assertChangeable(a, "ko'chirish");
        if (req.startAt().equals(a.getStartAt())) {
            throw new BadRequestException("Yangi vaqt hozirgi vaqt bilan bir xil");
        }
        Doctor doctor = a.getDoctor();
        if (!doctor.isActive()) {
            throw new BadRequestException("Shifokor hozir qabul qilmaydi");
        }

        // Xizmat o'zgarmaydi, shuning uchun davomiylik ham avvalgidek qoladi
        int duration = (int) ChronoUnit.MINUTES.between(a.getStartAt(), a.getEndAt());
        long memberId = a.getFamilyMemberId() == null ? 0L : a.getFamilyMemberId();
        LocalDateTime end = validateSlot(doctor, req.startAt(), duration, patientId, memberId, a.getId());
        LocalDate oldDate = a.getStartAt().toLocalDate();
        a.setStartAt(req.startAt());
        a.setEndAt(end);
        a.setStatus(AppointmentStatus.PENDING); // yangi vaqtni shifokor qayta tasdiqlaydi
        a.setReminderSentAt(null);
        markReminderIfSoon(a);
        saveGuarded(a);
        events.publishEvent(AppointmentMailEvent.of(MailType.RESCHEDULED, a));
        events.publishEvent(new SlotFreedEvent(doctor.getId(), oldDate)); // eski vaqt bo'shadi
        return AppointmentResponse.from(a);
    }

    @Transactional
    public AppointmentResponse cancelByPatient(Long patientId, Long appointmentId) {
        Appointment a = loadForPatient(patientId, appointmentId);
        assertChangeable(a, "bekor qilish");
        a.setStatus(AppointmentStatus.CANCELLED);
        events.publishEvent(AppointmentMailEvent.of(MailType.CANCELLED, a));
        events.publishEvent(new QueueChangedEvent());
        events.publishEvent(new SlotFreedEvent(a.getDoctor().getId(), a.getStartAt().toLocalDate()));
        return AppointmentResponse.from(a);
    }

    // ===================== SHIFOKOR =====================

    @Transactional
    public AppointmentResponse confirm(Long doctorUserId, Long appointmentId) {
        Appointment a = loadForDoctor(doctorUserId, appointmentId);
        if (a.getStatus() != AppointmentStatus.PENDING) {
            throw new BadRequestException("Faqat kutilayotgan qabulni tasdiqlash mumkin");
        }
        if (!a.getStartAt().isAfter(LocalDateTime.now(clock))) {
            throw new BadRequestException("Vaqti o'tgan qabulni tasdiqlab bo'lmaydi");
        }
        a.setStatus(AppointmentStatus.CONFIRMED);
        events.publishEvent(AppointmentMailEvent.of(MailType.CONFIRMED, a));
        return AppointmentResponse.from(a);
    }

    @Transactional
    public AppointmentResponse complete(Long doctorUserId, Long appointmentId) {
        return finish(doctorUserId, appointmentId, AppointmentStatus.COMPLETED);
    }

    @Transactional
    public AppointmentResponse markNoShow(Long doctorUserId, Long appointmentId) {
        return finish(doctorUserId, appointmentId, AppointmentStatus.NO_SHOW);
    }

    private AppointmentResponse finish(Long doctorUserId, Long appointmentId, AppointmentStatus target) {
        Appointment a = loadForDoctor(doctorUserId, appointmentId);
        if (!a.getStatus().isActive()) {
            throw new BadRequestException(a.getStatus().whyClosed());
        }
        // Bemor erta kelib navbatga qo'shilgan bo'lsa, shifokor uni belgilangan vaqtdan oldin ham qabul qila oladi
        if (a.getCheckedInAt() == null && a.getStartAt().isAfter(LocalDateTime.now(clock))) {
            throw new BadRequestException("Qabul vaqti hali kelmagan");
        }
        a.setStatus(target);
        events.publishEvent(new QueueChangedEvent());
        return AppointmentResponse.from(a);
    }

    // ===================== REGISTRATURA =====================

    /** Registrator bemor nomidan yozadi (telefon orqali yoki klinikaga kelganda). */
    @Transactional
    public AppointmentResponse bookByStaff(Long staffId, Long patientId, Long familyMemberId, Long doctorId,
                                           Long serviceId, LocalDateTime startAt) {
        User patient = userRepository.findById(patientId)
                .filter(u -> u.getRole() == Role.PATIENT)
                .orElseThrow(() -> new NotFoundException("Bemor topilmadi"));
        world.check(patient);
        if (!patient.isEnabled()) {
            throw new BadRequestException("Bu bemor akkaunti bloklangan");
        }
        FamilyMember member = familyMemberId == null ? null : familyService.getOwned(patientId, familyMemberId);
        Appointment created = create(patient, member, doctorId, serviceId, startAt, staffId);
        auditService.log(AuditAction.APPOINTMENT_BOOKED_BY_STAFF, "appointment", created.getId(),
                "bemor #" + patientId + (member == null ? "" : " (oila a'zosi: " + member.getFullName() + ")")
                        + ", shifokor #" + doctorId + ", " + startAt);
        return AppointmentResponse.from(created);
    }

    /** Registrator "2 soat oldin" qoidasisiz bekor qila oladi (masalan, bemor qo'ng'iroq qilib aytdi). */
    @Transactional
    public AppointmentResponse cancelByStaff(Long appointmentId) {
        Appointment a = load(appointmentId);
        if (!a.getStatus().isActive()) {
            throw new BadRequestException(a.getStatus().whyClosed());
        }
        a.setStatus(AppointmentStatus.CANCELLED);
        events.publishEvent(AppointmentMailEvent.of(MailType.CANCELLED, a));
        events.publishEvent(new QueueChangedEvent());
        events.publishEvent(new SlotFreedEvent(a.getDoctor().getId(), a.getStartAt().toLocalDate()));
        auditService.log(AuditAction.APPOINTMENT_CANCELLED_BY_STAFF, "appointment", a.getId(),
                "bemor #" + a.getPatient().getId() + ", " + a.getStartAt());
        return AppointmentResponse.from(a);
    }

    // ===================== yordamchi =====================

    /**
     * Yangi vaqt to'g'riligini tekshiradi va qabul tugash vaqtini qaytaradi.
     * excludeId: ko'chirilayotgan qabulning o'zi (yangi qabulda 0).
     */
    private LocalDateTime validateSlot(Doctor doctor, LocalDateTime start, int durationMinutes, Long patientId,
                                       long memberId, long excludeId) {
        LocalDateTime now = LocalDateTime.now(clock);

        // 1. Vaqt qoidalari
        if (!start.isAfter(now)) {
            throw new BadRequestException("O'tgan vaqtga yozilib bo'lmaydi");
        }
        int maxDays = props.booking().maxDaysAhead();
        if (start.toLocalDate().isAfter(now.toLocalDate().plusDays(maxDays))) {
            throw new BadRequestException("Ko'pi bilan " + maxDays + " kun oldinga yozilish mumkin");
        }
        slotService.assertValidSlot(doctor, start, durationMinutes); // ish kuni, ish soati, ta'til, slot boshi
        LocalDateTime end = start.plusMinutes(durationMinutes);

        // 2. Tez tekshiruvlar: foydalanuvchiga tushunarli xabar berish uchun
        if (appointmentRepository.patientHasOverlap(patientId, memberId, start, end, excludeId)) {
            throw new ConflictException(memberId == 0L ? "Sizda bu vaqtda boshqa qabul bor"
                    : "Bu oila a'zosining shu vaqtda boshqa qabuli bor");
        }
        if (!appointmentRepository.findActiveOverlapping(doctor.getId(), start, end, excludeId).isEmpty()) {
            throw new ConflictException("Bu vaqt allaqachon band");
        }
        return end;
    }

    /**
     * Asosiy himoya: baza cheklovi. Ikki so'rov bir vaqtda validateSlot'dan o'tib ketsa ham,
     * PostgreSQL ulardan faqat bittasini saqlaydi, ikkinchisi shu yerda xato beradi.
     */
    private void saveGuarded(Appointment appointment) {
        try {
            appointmentRepository.saveAndFlush(appointment);
        } catch (DataIntegrityViolationException e) {
            if (isOverlapViolation(e)) {
                throw new ConflictException("Bu vaqt allaqachon band");
            }
            throw e;
        }
    }

    /**
     * Qabul 24 soat ichida bo'lsa, bemor hozir tasdiq xatini oladi: alohida eslatma kerak emas.
     * Aks holda eslatmani ReminderJob qabuldan bir kun oldin yuboradi.
     */
    private void markReminderIfSoon(Appointment a) {
        LocalDateTime now = LocalDateTime.now(clock);
        if (!a.getStartAt().isAfter(now.plusHours(24))) {
            a.setReminderSentAt(now);
        }
    }

    /** Bekor qilish va ko'chirish uchun umumiy qoida: faol bo'lsin va kamida N soat qolgan bo'lsin. */
    private void assertChangeable(Appointment a, String action) {
        if (!a.getStatus().isActive()) {
            throw new BadRequestException("Bu qabulni " + action + " mumkin emas (holati: " + a.getStatus() + ")");
        }
        int minHours = props.booking().cancelMinHours();
        if (LocalDateTime.now(clock).plusHours(minHours).isAfter(a.getStartAt())) {
            throw new BadRequestException("Qabulni kamida " + minHours + " soat oldin " + action + " mumkin");
        }
    }

    private Appointment load(Long id) {
        Appointment a = appointmentRepository.findWithDetailsById(id)
                .orElseThrow(() -> new NotFoundException("Qabul topilmadi"));
        world.check(a.getPatient()); // boshqa dunyodagi qabul "topilmadi"
        return a;
    }

    private Appointment loadForPatient(Long patientId, Long appointmentId) {
        Appointment a = load(appointmentId);
        if (!a.getPatient().getId().equals(patientId)) {
            throw new NotFoundException("Qabul topilmadi"); // boshqaning qabuli borligini ham oshkor qilmaymiz
        }
        return a;
    }

    private Appointment loadForDoctor(Long doctorUserId, Long appointmentId) {
        Doctor doctor = doctorByUser(doctorUserId);
        Appointment a = load(appointmentId);
        if (!a.getDoctor().getId().equals(doctor.getId())) {
            throw new NotFoundException("Qabul topilmadi");
        }
        return a;
    }

    private Doctor doctorByUser(Long userId) {
        return doctorRepository.findByUserId(userId)
                .orElseThrow(() -> new NotFoundException("Shifokor profili topilmadi"));
    }

    private static boolean isOverlapViolation(DataIntegrityViolationException e) {
        String msg = e.getMostSpecificCause().getMessage();
        return msg != null && msg.contains(OVERLAP_CONSTRAINT);
    }
}
