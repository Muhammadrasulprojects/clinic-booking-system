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
import java.util.ArrayList;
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
    static final String PHONE = "+998 71 200 00 00";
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
            return Ics.calendar(new Ics.Meta(I18n.pick(lang, "BaxaMed: qabullarim", "BaxaMed: мои приёмы", "BaxaMed: my appointments"),
                    I18n.pick(lang, "Qabullar jadvali (7 kun oldin va 90 kun oldinga). Soatiga yangilanadi.",
                            "График приёмов (7 дней назад и 90 вперёд). Обновляется ежечасно.",
                            "Appointment schedule (7 days back, 90 ahead). Refreshes hourly.")),
                    events, clock.instant());
        }
        List<Ics.Event> events = appointmentRepository.findByPatientIdAndStartAtGreaterThanEqual(user.getId(),
                        now.minusDays(7), PageRequest.of(0, 200, Sort.by("startAt")))
                .stream().filter(a -> a.getStartAt().isBefore(now.plusDays(90)))
                .filter(a -> a.getStatus().isActive() || a.getStatus() == AppointmentStatus.COMPLETED)
                .map(a -> patientEvent(a, lang)).toList();
        return Ics.calendar(new Ics.Meta(I18n.pick(lang, "BaxaMed qabullari", "Приёмы в BaxaMed", "BaxaMed appointments"),
                I18n.pick(lang, "BaxaMed klinikasidagi qabullaringiz. Bir kun va 2 soat oldin eslatadi, soatiga yangilanadi.",
                        "Ваши приёмы в клинике BaxaMed. Напоминание за день и за 2 часа, обновляется ежечасно.",
                        "Your BaxaMed clinic appointments. Reminders a day and 2 hours before; refreshes hourly.")),
                events, clock.instant());
    }

    private Ics.Event patientEvent(Appointment a, String lang) {
        String doctor = a.getDoctor().getUser().getFullName();
        String specialty = NotificationTexts.specialty(a.getDoctor().getSpecialty().getName(), lang);
        String room = a.getDoctor().getRoom() == null ? null : a.getDoctor().getRoom().getName();
        boolean member = a.getFamilyMemberId() != null;
        String summary = mark(a) + I18n.pick(lang, "Qabul: ", "Приём: ", "Visit: ") + specialty + " · " + shortName(doctor)
                + (member ? " (" + a.getPersonName() + ")" : "");
        List<String> lines = new ArrayList<>();
        lines.add(state(a, lang));
        lines.add("");
        lines.add(I18n.pick(lang, "Shifokor: ", "Врач: ", "Doctor: ") + doctor);
        lines.add(I18n.pick(lang, "Yo'nalish: ", "Направление: ", "Specialty: ") + specialty);
        if (a.getServiceName() != null) lines.add(I18n.pick(lang, "Xizmat: ", "Услуга: ", "Service: ") + a.getServiceName());
        if (room != null) lines.add(I18n.pick(lang, "Xona: ", "Кабинет: ", "Room: ") + room);
        if (member) lines.add(I18n.pick(lang, "Bemor: ", "Пациент: ", "Patient: ") + a.getPersonName());
        lines.add("");
        if (a.getStatus().isActive()) {
            lines.add(I18n.pick(lang,
                    "10 daqiqa oldin keling, pasport yoki ID-kartani oling.",
                    "Приходите за 10 минут, возьмите паспорт или ID-карту.",
                    "Please arrive 10 minutes early with your passport or ID card."));
            lines.add(I18n.pick(lang,
                    "Ko'chirish yoki bekor qilish (kamida 2 soat oldin): ",
                    "Перенести или отменить (минимум за 2 часа): ",
                    "Reschedule or cancel (at least 2 hours ahead): ") + props.mail().siteUrl() + "/my/appointments");
        }
        lines.add(I18n.pick(lang, "Telefon: ", "Телефон: ", "Phone: ") + PHONE);
        return event(a, summary, String.join("\n", lines), address(lang), props.mail().siteUrl() + "/my/appointments",
                List.of(1440, ALARM_MINUTES), lang);
    }

    private Ics.Event doctorEvent(Appointment a, String lang) {
        // Kalendar Google/Apple serverlariga sinxronlanadi: tashxis yo'q, bemor ismi qisqartirilgan
        String summary = mark(a) + shortName(a.getPersonName())
                + (a.getServiceName() == null ? "" : " · " + a.getServiceName());
        List<String> lines = new ArrayList<>();
        lines.add(state(a, lang));
        if (a.getServiceName() != null) lines.add(I18n.pick(lang, "Xizmat: ", "Услуга: ", "Service: ") + a.getServiceName());
        if (a.getFamilyMemberId() != null) {
            lines.add(I18n.pick(lang, "Oila a'zosi (akkaunt egasi orqali yozilgan)", "Член семьи (записан владельцем аккаунта)",
                    "Family member (booked by the account owner)"));
        }
        lines.add(I18n.pick(lang, "Qabullar paneli: ", "Панель приёмов: ", "Appointments panel: ") + props.mail().siteUrl() + "/doctor");
        return event(a, summary, String.join("\n", lines), CLINIC, props.mail().siteUrl() + "/doctor", List.of(15), lang);
    }

    /** Sarlavha boshidagi belgi: kalendarda bir qarashda holat ko'rinadi. */
    private static String mark(Appointment a) {
        return switch (a.getStatus()) {
            case COMPLETED -> "✅ ";
            case PENDING -> "⏳ ";
            case CANCELLED, NO_SHOW -> "✖ ";
            default -> "🩺 ";
        };
    }

    private static String state(Appointment a, String lang) {
        return switch (a.getStatus()) {
            case CONFIRMED -> I18n.pick(lang, "Holat: tasdiqlangan", "Статус: подтверждён", "Status: confirmed");
            case PENDING -> I18n.pick(lang, "Holat: shifokor tasdiqlashi kutilmoqda", "Статус: ожидает подтверждения врача",
                    "Status: awaiting doctor's confirmation");
            case COMPLETED -> I18n.pick(lang, "Holat: qabul bo'lib o'tdi", "Статус: приём состоялся", "Status: completed");
            default -> I18n.pick(lang, "Holat: bekor qilingan", "Статус: отменён", "Status: cancelled");
        };
    }

    static String address(String lang) {
        return I18n.pick(lang,
                "BaxaMed klinikasi, Toshkent, Chilonzor tumani, Bunyodkor shoh ko'chasi, 12",
                "Клиника BaxaMed, Ташкент, Чиланзарский район, проспект Бунёдкор, 12",
                "BaxaMed clinic, 12 Bunyodkor Avenue, Chilonzor district, Tashkent");
    }

    private Ics.Event event(Appointment a, String summary, String description, String location, String url,
                            List<Integer> alarms, String lang) {
        ZoneId zone = clock.getZone();
        LocalDateTime end = a.getEndAt() != null ? a.getEndAt() : a.getStartAt().plusMinutes(30);
        boolean cancelled = a.getStatus() == AppointmentStatus.CANCELLED || a.getStatus() == AppointmentStatus.NO_SHOW;
        String status = cancelled ? "CANCELLED" : a.getStatus() == AppointmentStatus.PENDING ? "TENTATIVE" : "CONFIRMED";
        return new Ics.Event("appointment-" + a.getId() + "@baxamed.uz",
                a.getStartAt().atZone(zone).toInstant(), end.atZone(zone).toInstant(),
                summary, description, location, url, status,
                a.getStatus().isActive() ? alarms : List.of(),
                I18n.pick(lang, "Tibbiy qabul", "Медицинский приём", "Medical appointment"), null);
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
