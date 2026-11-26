package uz.klinika.portal;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import uz.klinika.appointment.Appointment;
import uz.klinika.appointment.AppointmentRepository;
import uz.klinika.appointment.AppointmentStatus;
import uz.klinika.common.BadRequestException;
import uz.klinika.common.I18n;
import uz.klinika.common.NotFoundException;
import uz.klinika.config.AppProperties;
import uz.klinika.doctor.Doctor;
import uz.klinika.doctor.DoctorRepository;
import uz.klinika.notification.NotificationTexts;
import uz.klinika.session.Tokens;
import uz.klinika.user.Role;
import uz.klinika.user.User;
import uz.klinika.user.UserRepository;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;

/**
 * Qabullarni telefon kalendariga qo'shish.
 * - Bitta qabul: .ics fayl (yuklab olinadi va kalendarga qo'shiladi).
 * - Obuna havolasi: maxfiy kalitli manzil; Google/Apple kalendari uni o'zi yangilab turadi, yangi qabullar
 *   va bekor qilinganlar avtomatik ko'rinadi. Havola o'g'irlansa, foydalanuvchi uni yangilaydi (eski kalit ishlamaydi).
 * Shifokor uchun ham ishlaydi: uning qabullari jadvali (bemorning faqat ism-sharifi qisqartirilgan holda).
 */
@Service
@RequiredArgsConstructor
public class CalendarService {

    static final String CLINIC = "BaxaMed klinikasi, Toshkent";
    static final int ALARM_MINUTES = 120;

    private final AppointmentRepository appointmentRepository;
    private final DoctorRepository doctorRepository;
    private final UserRepository userRepository;
    private final AppProperties props;
    private final Clock clock;

    public record Subscription(String url, String webcalUrl) {
    }

    @Transactional(readOnly = true)
    public String appointmentIcs(Long patientId, Long appointmentId) {
        Appointment a = appointmentRepository.findWithDetailsById(appointmentId)
                .filter(x -> x.getPatient().getId().equals(patientId))
                .orElseThrow(() -> new NotFoundException("Qabul topilmadi"));
        if (!a.getStatus().isActive()) {
            throw new BadRequestException("Bu qabul bekor qilingan yoki o'tib ketgan");
        }
        String lang = I18n.safe(a.getPatient().getLang());
        return Ics.calendar(I18n.pick(lang, "BaxaMed qabuli", "Приём в BaxaMed", "BaxaMed appointment"),
                List.of(patientEvent(a, lang)), clock.instant());
    }

    @Transactional(readOnly = true)
    public Subscription subscription(Long userId) {
        User user = load(userId);
        return user.getCalendarToken() == null ? new Subscription(null, null) : urls(user.getCalendarToken());
    }

    /** Yangi havola (eskisi darhol ishlamay qoladi). */
    @Transactional
    public Subscription regenerate(Long userId) {
        User user = load(userId);
        if (user.getRole() != Role.PATIENT && user.getRole() != Role.DOCTOR) {
            throw new BadRequestException("Kalendar faqat bemor va shifokorlar uchun");
        }
        user.setCalendarToken(Tokens.random(24));
        return urls(user.getCalendarToken());
    }

    @Transactional
    public void disable(Long userId) {
        load(userId).setCalendarToken(null);
    }

    /** Ochiq manzil: kalit to'g'ri bo'lsa, 7 kun oldingi va 90 kun keyingi qabullar. */
    @Transactional(readOnly = true)
    public String feed(String token) {
        if (token == null || token.length() < 20) throw new NotFoundException("Kalendar topilmadi");
        User user = userRepository.findByCalendarToken(token)
                .filter(User::isEnabled)
                .orElseThrow(() -> new NotFoundException("Kalendar topilmadi"));
        LocalDateTime now = LocalDateTime.now(clock);
        String lang = I18n.safe(user.getLang());
        if (user.getRole() == Role.DOCTOR) {
            Doctor doctor = doctorRepository.findByUserId(user.getId())
                    .orElseThrow(() -> new NotFoundException("Kalendar topilmadi"));
            List<Ics.Event> events = appointmentRepository
                    .findByDoctorIdAndStartAtGreaterThanEqualAndStartAtLessThanOrderByStartAtAsc(
                            doctor.getId(), now.minusDays(7), now.plusDays(90))
                    .stream().filter(a -> a.getStatus().isActive() || a.getStatus() == AppointmentStatus.COMPLETED)
                    .map(a -> doctorEvent(a, lang)).toList();
            return Ics.calendar(I18n.pick(lang, "BaxaMed: qabullarim", "BaxaMed: мои приёмы", "BaxaMed: my appointments"),
                    events, clock.instant());
        }
        List<Ics.Event> events = appointmentRepository.findByPatientIdAndStartAtGreaterThanEqual(user.getId(),
                        now.minusDays(7), PageRequest.of(0, 200, Sort.by("startAt")))
                .stream().filter(a -> a.getStartAt().isBefore(now.plusDays(90)))
                .filter(a -> a.getStatus().isActive() || a.getStatus() == AppointmentStatus.COMPLETED)
                .map(a -> patientEvent(a, lang)).toList();
        return Ics.calendar(I18n.pick(lang, "BaxaMed qabullari", "Приёмы в BaxaMed", "BaxaMed appointments"),
                events, clock.instant());
    }

    private Ics.Event patientEvent(Appointment a, String lang) {
        String doctor = a.getDoctor().getUser().getFullName();
        String specialty = NotificationTexts.specialty(a.getDoctor().getSpecialty().getName(), lang);
        String room = a.getDoctor().getRoom() == null ? null : a.getDoctor().getRoom().getName();
        String summary = I18n.pick(lang, "Qabul: ", "Приём: ", "Appointment: ") + specialty
                + (a.getFamilyMemberId() != null ? " (" + a.getPersonName() + ")" : "");
        StringBuilder description = new StringBuilder();
        description.append(I18n.pick(lang, "Shifokor: ", "Врач: ", "Doctor: ")).append(doctor);
        if (a.getServiceName() != null) {
            description.append('\n').append(I18n.pick(lang, "Xizmat: ", "Услуга: ", "Service: ")).append(a.getServiceName());
        }
        if (room != null) description.append('\n').append(I18n.pick(lang, "Xona: ", "Кабинет: ", "Room: ")).append(room);
        description.append('\n').append(I18n.pick(lang,
                "Rejangiz o'zgarsa, qabulni kamida 2 soat oldin bekor qiling: ",
                "Если планы изменятся, отмените приём минимум за 2 часа: ",
                "If your plans change, cancel at least 2 hours ahead: ")).append(props.mail().siteUrl()).append("/my/appointments");
        return event(a, summary, description.toString(), room == null ? CLINIC : CLINIC + ", " + room);
    }

    private Ics.Event doctorEvent(Appointment a, String lang) {
        // Kalendar Google/Apple serverlariga sinxronlanadi: tashxis yo'q, bemor ismi qisqartirilgan
        String summary = I18n.pick(lang, "Qabul: ", "Приём: ", "Appointment: ") + shortName(a.getPersonName());
        String description = a.getServiceName() == null ? null : a.getServiceName();
        return event(a, summary, description, CLINIC);
    }

    private Ics.Event event(Appointment a, String summary, String description, String location) {
        ZoneId zone = clock.getZone();
        LocalDateTime end = a.getEndAt() != null ? a.getEndAt() : a.getStartAt().plusMinutes(30);
        return new Ics.Event("appointment-" + a.getId() + "@baxamed.uz",
                a.getStartAt().atZone(zone).toInstant(), end.atZone(zone).toInstant(),
                summary, description, location,
                a.getStatus() == AppointmentStatus.CANCELLED || a.getStatus() == AppointmentStatus.NO_SHOW,
                a.getStatus().isActive() ? ALARM_MINUTES : 0);
    }

    /** "Aliyev Valijon Karimovich" -> "Aliyev V." */
    static String shortName(String fullName) {
        if (fullName == null || fullName.isBlank()) return "?";
        String[] parts = fullName.trim().split("\\s+");
        return parts.length == 1 ? parts[0] : parts[0] + " " + parts[1].charAt(0) + ".";
    }

    private Subscription urls(String token) {
        // Kalendar ilovasi backendga to'g'ridan-to'g'ri emas, sayt manzili orqali murojaat qiladi (nginx /api ni uzatadi)
        String url = props.mail().siteUrl() + "/api/calendar/" + token + ".ics";
        return new Subscription(url, url.replaceFirst("^https?://", "webcal://"));
    }

    private User load(Long id) {
        return userRepository.findById(id).orElseThrow(() -> new NotFoundException("Foydalanuvchi topilmadi"));
    }
}
