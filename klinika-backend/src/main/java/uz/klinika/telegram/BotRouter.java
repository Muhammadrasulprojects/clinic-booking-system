package uz.klinika.telegram;

import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Sort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import uz.klinika.appointment.Appointment;
import uz.klinika.appointment.AppointmentRepository;
import uz.klinika.appointment.AppointmentResponse;
import uz.klinika.appointment.AppointmentService;
import uz.klinika.appointment.BookAppointmentRequest;
import uz.klinika.changerequest.ChangeRequestRepository;
import uz.klinika.changerequest.RequestStatus;
import uz.klinika.common.I18n;
import uz.klinika.common.PageRequests;
import uz.klinika.config.AppProperties;
import uz.klinika.doctor.Doctor;
import uz.klinika.doctor.DoctorRepository;
import uz.klinika.errorlog.ErrorLogService;
import uz.klinika.lab.LabResult;
import uz.klinika.lab.LabResultRepository;
import uz.klinika.notification.NotificationTexts;
import uz.klinika.orders.OrderRepository;
import uz.klinika.schedule.SlotResponse;
import uz.klinika.schedule.SlotService;
import uz.klinika.security.CurrentUser;
import uz.klinika.stock.StockResponses;
import uz.klinika.stock.StockService;
import uz.klinika.user.Role;
import uz.klinika.user.User;
import uz.klinika.user.UserRepository;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Supplier;

import static uz.klinika.telegram.BotReply.Button.act;
import static uz.klinika.telegram.BotReply.Button.link;
import static uz.klinika.telegram.BotReply.h;

/**
 * Bot menyulari (16.7). Har bir rol o'z menyusini ko'radi, hammasi tugmalar bilan (buyruq yodlash shart emas):
 *  - bemor: qabullarim (bekor qilish bilan), qabulga yozilish (mutaxassislik → shifokor → kun → vaqt), navbatim,
 *    tahlil natijalari, klinika ma'lumoti;
 *  - shifokor: bugungi va ertangi jadval;
 *  - registrator, kassir, admin: bugungi ko'rsatkichlar (admin uchun so'rovlar va xatolar ham);
 *  - laborant: tahlil navbati; omborchi: kam qolgan va muddati o'tayotgan dorilar.
 * Ulanmagan chat faqat ochiq ma'lumotni ko'radi (klinika, shifokorlar) va saytda ulash yo'lini.
 *
 * Tugma ma'lumoti (callback_data, 64 baytgacha) qisqa kodlar: "m" menyu, "a" qabullar, "ac:12" bekor qilishni
 * so'rash, "acy:12" bekor qilish, "b" yozilish, "bs:3" mutaxassislik, "bd:7" shifokor kunlari,
 * "bt:7:20261215" vaqtlar, "bk:7:202612151000" tasdiqlash, "by:..." yozish, "q" navbat, "r" natijalar,
 * "i" klinika, "l" / "l:ru" til, "dt" / "dn" shifokor jadvali, "st" bugun, "lq" tahlil navbati, "sk" ombor.
 * Har bir amal xizmat qatlami orqali bajariladi: saytdagi qoidalar (bekor qilish muddati, band vaqt) shu yerda ham amal qiladi.
 */
@Slf4j
@Service
public class BotRouter {

    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("yyyyMMdd");
    private static final DateTimeFormatter SLOT = DateTimeFormatter.ofPattern("yyyyMMddHHmm");
    private static final DateTimeFormatter HM = DateTimeFormatter.ofPattern("HH:mm");
    private static final String PHONE = "+998 71 200 00 00";

    private final UserRepository users;
    private final TelegramService linking;
    private final AppointmentRepository appointments;
    private final AppointmentService appointmentService;
    private final SlotService slots;
    private final DoctorRepository doctors;
    private final LabResultRepository labResults;
    private final OrderRepository orders;
    private final StockService stock;
    private final ChangeRequestRepository changeRequests;
    private final ErrorLogService errorLog;
    private final JdbcTemplate jdbc;
    private final AppProperties props;
    private final Clock clock;
    private final TransactionTemplate readTx;

    public BotRouter(UserRepository users, TelegramService linking, AppointmentRepository appointments,
                     AppointmentService appointmentService, SlotService slots, DoctorRepository doctors,
                     LabResultRepository labResults, OrderRepository orders, StockService stock,
                     ChangeRequestRepository changeRequests, ErrorLogService errorLog, JdbcTemplate jdbc,
                     AppProperties props, Clock clock, PlatformTransactionManager txManager) {
        this.users = users;
        this.linking = linking;
        this.appointments = appointments;
        this.appointmentService = appointmentService;
        this.slots = slots;
        this.doctors = doctors;
        this.labResults = labResults;
        this.orders = orders;
        this.stock = stock;
        this.changeRequests = changeRequests;
        this.errorLog = errorLog;
        this.jdbc = jdbc;
        this.props = props;
        this.clock = clock;
        this.readTx = new TransactionTemplate(txManager);
        this.readTx.setReadOnly(true);
    }

    // =====================================================================
    // Kirish nuqtalari
    // =====================================================================

    /** Matnli xabar (buyruq). tgLang: Telegram ilovasi tili (ulanmagan chat uchun). */
    public BotReply onText(long chatId, String text, String tgLang) {
        String[] parts = text.trim().split("\\s+", 2);
        String command = parts[0].toLowerCase();
        int at = command.indexOf('@'); // "/start@baxamed_bot"
        if (at > 0) command = command.substring(0, at);

        if (command.equals("/start") && parts.length > 1) {
            String linked = linking.linkByCode(parts[1].trim(), chatId);
            Optional<User> u = users.findByTelegramChatId(chatId);
            return u.isPresent() ? withMenu(u.get(), BotReply.builder().line("✅ " + h(linked)).build()) : BotReply.of(h(linked));
        }
        if (command.equals("/uzish") || command.equals("/stop")) return BotReply.of(h(linking.unlinkByChat(chatId)));

        String data = switch (command) {
            case "/qabullar", "/appointments" -> "a";
            case "/yozilish", "/book" -> "b";
            case "/navbat", "/queue" -> "q";
            case "/natijalar", "/results" -> "r";
            case "/bugun", "/today" -> "today";
            case "/klinika", "/clinic" -> "i";
            case "/til", "/lang", "/language" -> "l";
            default -> "m";
        };
        return onCallback(chatId, data, tgLang);
    }

    /** Tugma bosildi. Javob o'sha xabarning o'rniga chiziladi. */
    public BotReply onCallback(long chatId, String data, String tgLang) {
        Optional<User> found = users.findByTelegramChatId(chatId);
        if (found.isEmpty() || !found.get().isEnabled()) return guest(data, lang(tgLang));
        User user = found.get();
        return as(user, () -> route(user, data == null ? "m" : data));
    }

    // =====================================================================
    // Yo'naltirish
    // =====================================================================

    private BotReply route(User user, String data) {
        String[] p = data.split(":");
        String l = user.getLang();
        Role role = user.getRole();
        try {
            return switch (p[0]) {
                case "i" -> clinic(l, true);
                case "l" -> p.length > 1 ? setLang(user, p[1]) : langMenu(l);
                case "a" -> role == Role.PATIENT ? myAppointments(user) : menu(user);
                case "ac" -> cancelAsk(user, Long.parseLong(p[1]));
                case "acy" -> cancelDo(user, Long.parseLong(p[1]));
                case "b" -> role == Role.PATIENT ? specialties(l) : menu(user);
                case "bs" -> doctorsOf(l, Long.parseLong(p[1]));
                case "bd" -> days(l, Long.parseLong(p[1]));
                case "bt" -> times(l, Long.parseLong(p[1]), LocalDate.parse(p[2], DAY));
                case "bk" -> bookAsk(l, Long.parseLong(p[1]), LocalDateTime.parse(p[2], SLOT));
                case "by" -> bookDo(user, Long.parseLong(p[1]), LocalDateTime.parse(p[2], SLOT));
                case "q" -> role == Role.PATIENT ? myQueue(user) : menu(user);
                case "r" -> role == Role.PATIENT ? myResults(user) : menu(user);
                case "today" -> switch (role) {
                    case PATIENT -> myQueue(user);
                    case DOCTOR -> doctorDay(user, 0);
                    case LABORANT -> labQueue(l);
                    case WAREHOUSE -> stockAlerts(l);
                    default -> staffToday(user);
                };
                case "dt" -> doctorDay(user, 0);
                case "dn" -> doctorDay(user, 1);
                case "st" -> staffToday(user);
                case "lq" -> labQueue(l);
                case "sk" -> stockAlerts(l);
                default -> menu(user);
            };
        } catch (RuntimeException e) {
            // Saytdagi qoida buzildi (masalan, bekor qilish muddati o'tgan) yoki ma'lumot eskirgan
            log.debug("Bot amali bajarilmadi ({}): {}", data, e.getMessage());
            return BotReply.builder()
                    .line("⚠️ " + h(I18n.tr(String.valueOf(e.getMessage()), l)))
                    .row(back(l))
                    .build();
        }
    }

    // =====================================================================
    // Menyular
    // =====================================================================

    BotReply menu(User user) {
        return withMenu(user, BotReply.builder()
                .line(pick(user.getLang(), "Assalomu alaykum, <b>", "Здравствуйте, <b>", "Hello, <b>") + h(user.getFullName()) + "</b>!")
                .line(pick(user.getLang(), "Nima qilamiz?", "Что сделаем?", "What would you like to do?"))
                .build());
    }

    private BotReply withMenu(User user, BotReply head) {
        String l = user.getLang();
        BotReply.Builder b = BotReply.builder().line(head.text());
        switch (user.getRole()) {
            case PATIENT -> b
                    .row(act(pick(l, "🗓 Qabullarim", "🗓 Мои приёмы", "🗓 My visits"), "a"),
                            act(pick(l, "➕ Yozilish", "➕ Записаться", "➕ Book"), "b"))
                    .row(act(pick(l, "🎫 Navbatim", "🎫 Моя очередь", "🎫 My queue"), "q"),
                            act(pick(l, "🧪 Natijalar", "🧪 Результаты", "🧪 Results"), "r"));
            case DOCTOR -> b.row(act(pick(l, "📅 Bugun", "📅 Сегодня", "📅 Today"), "dt"),
                    act(pick(l, "📆 Ertaga", "📆 Завтра", "📆 Tomorrow"), "dn"));
            case LABORANT -> b.row(act(pick(l, "🧪 Tahlil navbati", "🧪 Очередь анализов", "🧪 Test queue"), "lq"));
            case WAREHOUSE -> b.row(act(pick(l, "📦 Ombor holati", "📦 Состояние склада", "📦 Stock status"), "sk"));
            default -> b.row(act(pick(l, "📊 Bugungi holat", "📊 Сегодня в клинике", "📊 Today"), "st"));
        }
        b.row(act(pick(l, "🏥 Klinika", "🏥 Клиника", "🏥 Clinic"), "i"), act(pick(l, "🌐 Til", "🌐 Язык", "🌐 Language"), "l"));
        String site = site("/");
        if (site != null) b.row(link(pick(l, "Saytni ochish", "Открыть сайт", "Open the website"), site));
        return b.build();
    }

    /** Ulanmagan chat: ochiq ma'lumot va ulash yo'li. */
    private BotReply guest(String data, String l) {
        if ("i".equals(data)) return clinic(l, false);
        if (data != null && data.startsWith("l:")) {
            return BotReply.builder().line(pick(l, "Tilni saytdagi profilingiz bilan ulangandan keyin o'zgartirish mumkin.",
                    "Язык можно сменить после подключения профиля на сайте.", "You can change the language after connecting your profile.")).row(act("⬅️", "m")).build();
        }
        BotReply.Builder b = BotReply.builder()
                .line(pick(l, "👋 <b>BaxaMed klinikasi</b> boti", "👋 Бот <b>клиники BaxaMed</b>", "👋 <b>BaxaMed clinic</b> bot"))
                .line("")
                .line(pick(l,
                        "Bu yerda qabulga yozilish, qabullaringiz, navbat va tahlil natijalari bir bosishda. Boshlash uchun saytdagi profilingizni ulang: <b>Profil → Telegram → Ulash</b>.",
                        "Здесь запись к врачу, ваши приёмы, очередь и результаты анализов в одно нажатие. Чтобы начать, подключите профиль на сайте: <b>Профиль → Telegram → Подключить</b>.",
                        "Book visits, see your appointments, queue and test results in one tap. To start, connect your profile on the website: <b>Profile → Telegram → Connect</b>."))
                .row(act(pick(l, "🏥 Klinika haqida", "🏥 О клинике", "🏥 About the clinic"), "i"));
        String profile = site("/profile");
        if (profile != null) b.row(link(pick(l, "🔗 Profilni ulash", "🔗 Подключить профиль", "🔗 Connect profile"), profile));
        return b.build();
    }

    private BotReply clinic(String l, boolean linked) {
        BotReply.Builder b = BotReply.builder()
                .line("🏥 <b>" + pick(l, "BaxaMed klinikasi", "Клиника BaxaMed", "BaxaMed clinic") + "</b>")
                .line("")
                .line("📍 " + pick(l, "Toshkent, Chilonzor tumani, Bunyodkor shoh ko'chasi, 12",
                        "Ташкент, Чиланзарский район, проспект Бунёдкор, 12", "12 Bunyodkor Avenue, Chilonzor, Tashkent"))
                .line("🕗 " + pick(l, "Du–Sh, 08:00–20:00", "Пн–Сб, 08:00–20:00", "Mon–Sat, 08:00–20:00"))
                .line("📞 " + PHONE)
                .row(link(pick(l, "🗺 Xaritada", "🗺 На карте", "🗺 On the map"),
                        "https://maps.google.com/?q=Bunyodkor+12+Chilonzor+Tashkent"));
        String doctorsPage = site("/doctors");
        if (doctorsPage != null) b.row(link(pick(l, "👨‍⚕️ Shifokorlar", "👨‍⚕️ Врачи", "👨‍⚕️ Doctors"), doctorsPage));
        b.row(act(linked ? pick(l, "⬅️ Menyu", "⬅️ Меню", "⬅️ Menu") : "⬅️", "m"));
        return b.build();
    }

    private BotReply langMenu(String l) {
        return BotReply.builder()
                .line(pick(l, "Tilni tanlang:", "Выберите язык:", "Choose a language:"))
                .row(act("🇺🇿 O'zbekcha", "l:uz"), act("🇷🇺 Русский", "l:ru"), act("🇬🇧 English", "l:en"))
                .row(back(l))
                .build();
    }

    private BotReply setLang(User user, String code) {
        if (List.of("uz", "ru", "en").contains(code)) {
            users.findById(user.getId()).ifPresent(u -> {
                u.setLang(code);
                users.save(u);
            });
            user.setLang(code);
        }
        return menu(user);
    }

    // =====================================================================
    // Bemor
    // =====================================================================

    private BotReply myAppointments(User user) {
        String l = user.getLang();
        return read(() -> {
            List<Appointment> list = appointments.findByPatientIdAndStartAtGreaterThanEqual(
                            user.getId(), LocalDateTime.now(clock), PageRequests.of(0, 20, Sort.by("startAt").ascending()))
                    .getContent().stream().filter(a -> a.getStatus().isActive()).limit(6).toList();
            BotReply.Builder b = BotReply.builder();
            if (list.isEmpty()) {
                b.line(pick(l, "Sizda kelgusi qabullar yo'q.", "У вас нет предстоящих приёмов.", "You have no upcoming appointments."))
                        .row(act(pick(l, "➕ Qabulga yozilish", "➕ Записаться", "➕ Book a visit"), "b"));
            } else {
                b.line("🗓 <b>" + pick(l, "Yaqin qabullaringiz", "Ближайшие приёмы", "Upcoming visits") + "</b>").line("");
                List<BotReply.Button> cancel = new ArrayList<>();
                for (Appointment a : list) {
                    b.line("• <b>" + NotificationTexts.when(a.getStartAt(), l) + "</b>")
                            .line("   " + h(a.getDoctor().getUser().getFullName()) + ", "
                                    + h(NotificationTexts.specialty(a.getDoctor().getSpecialty().getName(), l))
                                    + (a.getFamilyMember() != null ? " · " + h(a.getFamilyMember().getFullName()) : ""));
                    cancel.add(act("❌ " + a.getStartAt().format(DateTimeFormatter.ofPattern("dd.MM HH:mm")), "ac:" + a.getId()));
                }
                b.line("").line(pick(l, "Bekor qilish uchun vaqtni tanlang:", "Чтобы отменить, выберите время:", "To cancel, pick the time:"));
                b.grid(cancel, 2);
            }
            return b.row(back(l)).build();
        });
    }

    private BotReply cancelAsk(User user, long id) {
        String l = user.getLang();
        return read(() -> {
            Appointment a = ownActive(user, id);
            return BotReply.builder()
                    .line(pick(l, "Rostdan ham bekor qilasizmi?", "Точно отменить?", "Cancel this visit?"))
                    .line("<b>" + NotificationTexts.when(a.getStartAt(), l) + "</b>, " + h(a.getDoctor().getUser().getFullName()))
                    .row(act(pick(l, "✅ Ha, bekor qilish", "✅ Да, отменить", "✅ Yes, cancel"), "acy:" + id),
                            act(pick(l, "Yo'q", "Нет", "No"), "a"))
                    .build();
        });
    }

    private BotReply cancelDo(User user, long id) {
        appointmentService.cancelByPatient(user.getId(), id);
        String l = user.getLang();
        return BotReply.builder()
                .line("✅ " + pick(l, "Qabul bekor qilindi. Vaqt boshqa bemorlar uchun bo'shadi.",
                        "Приём отменён. Время освободилось для других пациентов.", "The visit is cancelled. The slot is free for others."))
                .row(act(pick(l, "🗓 Qabullarim", "🗓 Мои приёмы", "🗓 My visits"), "a"), back(l))
                .build();
    }

    private Appointment ownActive(User user, long id) {
        Appointment a = appointments.findById(id)
                .filter(x -> x.getPatient().getId().equals(user.getId()))
                .orElseThrow(() -> new uz.klinika.common.NotFoundException("Qabul topilmadi"));
        if (!a.getStatus().isActive()) throw new uz.klinika.common.BadRequestException(a.getStatus().whyClosed());
        return a;
    }

    private BotReply specialties(String l) {
        List<Map<String, Object>> rows = jdbc.queryForList("""
                SELECT s.id, s.name FROM specialties s
                WHERE EXISTS (SELECT 1 FROM doctors d JOIN users u ON u.id = d.user_id
                              WHERE d.specialty_id = s.id AND d.active AND u.enabled AND NOT u.demo)
                ORDER BY s.name""");
        List<BotReply.Button> buttons = rows.stream()
                .map(r -> act(NotificationTexts.specialty((String) r.get("name"), l), "bs:" + r.get("id"))).toList();
        return BotReply.builder()
                .line("➕ <b>" + pick(l, "Qabulga yozilish", "Запись на приём", "Book a visit") + "</b>")
                .line(pick(l, "1/4. Mutaxassislikni tanlang:", "1/4. Выберите специальность:", "1/4. Choose a specialty:"))
                .grid(buttons, 2)
                .row(back(l))
                .build();
    }

    private BotReply doctorsOf(String l, long specialtyId) {
        List<Map<String, Object>> rows = jdbc.queryForList("""
                SELECT d.id, u.full_name, d.experience_years FROM doctors d JOIN users u ON u.id = d.user_id
                WHERE d.specialty_id = ? AND d.active AND u.enabled AND NOT u.demo ORDER BY u.full_name""", specialtyId);
        BotReply.Builder b = BotReply.builder()
                .line(pick(l, "2/4. Shifokorni tanlang:", "2/4. Выберите врача:", "2/4. Choose a doctor:"));
        for (Map<String, Object> r : rows) {
            Object years = r.get("experience_years");
            String label = r.get("full_name") + (years != null ? " · " + years + pick(l, " yil", " л.", " yrs") : "");
            b.row(act("👨‍⚕️ " + label, "bd:" + r.get("id")));
        }
        return b.row(act("⬅️", "b")).build();
    }

    private BotReply days(String l, long doctorId) {
        Doctor doctor = realDoctor(doctorId);
        LocalDate today = LocalDate.now(clock);
        List<BotReply.Button> buttons = new ArrayList<>();
        for (int i = 0; i < 14 && buttons.size() < 8; i++) {
            LocalDate d = today.plusDays(i);
            int free = slots.availableSlots(doctorId, d, null).size();
            if (free > 0) buttons.add(act(NotificationTexts.day(d, l) + " (" + free + ")", "bt:" + doctorId + ":" + d.format(DAY)));
        }
        String name = read(() -> doctors.findById(doctor.getId()).map(x -> x.getUser().getFullName()).orElse(""));
        BotReply.Builder b = BotReply.builder()
                .line("👨‍⚕️ <b>" + h(name) + "</b>")
                .line(pick(l, "3/4. Kunni tanlang (qavsda bo'sh vaqtlar soni):", "3/4. Выберите день (в скобках — свободное время):",
                        "3/4. Choose a day (free slots in brackets):"));
        if (buttons.isEmpty()) {
            b.line("").line(pick(l, "Yaqin ikki haftada bo'sh vaqt yo'q.", "В ближайшие две недели свободного времени нет.",
                    "No free time in the next two weeks."));
        }
        return b.grid(buttons, 2).row(act("⬅️", "b")).build();
    }

    private BotReply times(String l, long doctorId, LocalDate day) {
        realDoctor(doctorId);
        List<SlotResponse> free = slots.availableSlots(doctorId, day, null);
        List<BotReply.Button> buttons = free.stream().limit(32)
                .map(s -> act(s.startAt().format(HM), "bk:" + doctorId + ":" + s.startAt().format(SLOT))).toList();
        BotReply.Builder b = BotReply.builder()
                .line("📅 <b>" + NotificationTexts.day(day, l) + "</b>")
                .line(pick(l, "4/4. Vaqtni tanlang:", "4/4. Выберите время:", "4/4. Choose the time:"));
        if (buttons.isEmpty()) b.line(pick(l, "Bu kunda bo'sh vaqt qolmadi.", "На этот день времени не осталось.", "No time left this day."));
        return b.grid(buttons, 4).row(act("⬅️", "bd:" + doctorId)).build();
    }

    private BotReply bookAsk(String l, long doctorId, LocalDateTime at) {
        String name = read(() -> realDoctor(doctorId).getUser().getFullName());
        return BotReply.builder()
                .line(pick(l, "Tasdiqlaysizmi?", "Подтвердите запись:", "Confirm the booking:"))
                .line("")
                .line("👨‍⚕️ " + h(name))
                .line("🕐 <b>" + NotificationTexts.when(at, l) + "</b>")
                .row(act(pick(l, "✅ Yozilish", "✅ Записаться", "✅ Book"), "by:" + doctorId + ":" + at.format(SLOT)),
                        act(pick(l, "Boshqa vaqt", "Другое время", "Other time"), "bt:" + doctorId + ":" + at.toLocalDate().format(DAY)))
                .build();
    }

    private BotReply bookDo(User user, long doctorId, LocalDateTime at) {
        realDoctor(doctorId);
        AppointmentResponse booked = appointmentService.book(user.getId(), new BookAppointmentRequest(doctorId, null, null, at));
        String l = user.getLang();
        return BotReply.builder()
                .line("🎉 <b>" + pick(l, "Yozildingiz!", "Вы записаны!", "You're booked!") + "</b>")
                .line("")
                .line("👨‍⚕️ " + h(booked.doctorName()))
                .line("🕐 " + NotificationTexts.when(booked.startAt(), l))
                .line("")
                .line(pick(l, "Qabuldan bir kun oldin shu yerga eslatma keladi. Klinikaga kelganda registraturaga ismingizni ayting.",
                        "За день до приёма сюда придёт напоминание. В клинике назовите своё имя в регистратуре.",
                        "You'll get a reminder here a day before. At the clinic, tell reception your name."))
                .row(act(pick(l, "🗓 Qabullarim", "🗓 Мои приёмы", "🗓 My visits"), "a"), back(l))
                .build();
    }

    /** Faqat faol, haqiqiy (demo emas) shifokor: bot foydalanuvchilari haqiqiy dunyoda. */
    private Doctor realDoctor(long doctorId) {
        return read(() -> doctors.findById(doctorId)
                .filter(d -> d.isActive() && !d.getUser().isDemo() && d.getUser().isEnabled())
                .orElseThrow(() -> new uz.klinika.common.NotFoundException("Shifokor topilmadi")));
    }

    private BotReply myQueue(User user) {
        String l = user.getLang();
        return read(() -> {
            LocalDate today = LocalDate.now(clock);
            List<Appointment> mine = appointments.findByPatientIdAndStartAtGreaterThanEqual(user.getId(), today.atStartOfDay(),
                            PageRequests.of(0, 10, Sort.by("startAt").ascending()))
                    .getContent().stream()
                    .filter(a -> a.getStartAt().toLocalDate().equals(today) && a.getStatus().isActive()).toList();
            BotReply.Builder b = BotReply.builder().line("🎫 <b>" + pick(l, "Bugungi navbat", "Очередь сегодня", "Today's queue") + "</b>").line("");
            if (mine.isEmpty()) {
                b.line(pick(l, "Bugun qabulingiz yo'q.", "Сегодня у вас нет приёма.", "You have no visit today."));
            }
            for (Appointment a : mine) {
                b.line("👨‍⚕️ " + h(a.getDoctor().getUser().getFullName()) + ", " + a.getStartAt().format(HM));
                if (a.getCalledAt() != null) {
                    b.line("🔔 <b>" + pick(l, "Sizni chaqirishdi! Xonaga kiring.", "Вас вызвали! Проходите в кабинет.",
                            "You've been called! Please go in.") + "</b>");
                } else if (a.getCheckedInAt() != null && a.getQueueNumber() != null) {
                    long ahead = appointments.findQueue(today.atStartOfDay(), today.plusDays(1).atStartOfDay(), false).stream()
                            .filter(x -> x.getDoctor().getId().equals(a.getDoctor().getId()) && x.getCalledAt() == null
                                    && x.getCheckedInAt() != null && x.getStatus().isActive()
                                    && x.getQueueNumber() != null && x.getQueueNumber() < a.getQueueNumber())
                            .count();
                    b.line(pick(l, "Talon: <b>", "Талон: <b>", "Ticket: <b>") + AppointmentResponse.ticket(a.getQueueNumber()) + "</b>")
                            .line(ahead == 0
                                    ? pick(l, "Siz navbatda birinchisiz.", "Вы первый в очереди.", "You're next.")
                                    : pick(l, "Oldingizda: ", "Перед вами: ", "Ahead of you: ") + ahead);
                } else {
                    b.line(pick(l, "Klinikaga kelganingizda registraturada ro'yxatdan o'ting: talon raqami shu yerda ko'rinadi.",
                            "Придя в клинику, отметьтесь в регистратуре: номер талона появится здесь.",
                            "When you arrive, check in at reception: your ticket number will show here."));
                }
                b.line("");
            }
            return b.row(act(pick(l, "🔄 Yangilash", "🔄 Обновить", "🔄 Refresh"), "q"), back(l)).build();
        });
    }

    private BotReply myResults(User user) {
        String l = user.getLang();
        return read(() -> {
            List<LabResult> list = labResults.findByPatient(user.getId()).stream().limit(8).toList();
            BotReply.Builder b = BotReply.builder().line("🧪 <b>" + pick(l, "Tahlil natijalari", "Результаты анализов", "Test results") + "</b>").line("");
            if (list.isEmpty()) b.line(pick(l, "Hozircha natija yo'q.", "Результатов пока нет.", "No results yet."));
            for (LabResult r : list) {
                b.line("• " + h(r.getTitle()) + " — " + NotificationTexts.day(r.getCreatedAt().toLocalDate(), l));
            }
            String page = site("/my/results");
            if (page != null && !list.isEmpty()) {
                b.line("").line(pick(l, "Fayllarni saytda xavfsiz yuklab olasiz:", "Файлы можно безопасно скачать на сайте:",
                        "Download the files securely on the website:"));
                b.row(link(pick(l, "📄 Natijalarni ochish", "📄 Открыть результаты", "📄 Open results"), page));
            }
            return b.row(back(l)).build();
        });
    }

    // =====================================================================
    // Xodimlar
    // =====================================================================

    private BotReply doctorDay(User user, int plusDays) {
        String l = user.getLang();
        if (user.getRole() != Role.DOCTOR) return menu(user);
        return read(() -> {
            Doctor d = doctors.findByUserId(user.getId()).orElseThrow(() -> new uz.klinika.common.NotFoundException("Shifokor profili topilmadi"));
            LocalDate day = LocalDate.now(clock).plusDays(plusDays);
            List<Appointment> list = appointments.findByDoctorIdAndStartAtGreaterThanEqualAndStartAtLessThanOrderByStartAtAsc(
                    d.getId(), day.atStartOfDay(), day.plusDays(1).atStartOfDay()).stream()
                    .filter(a -> a.getStatus() != uz.klinika.appointment.AppointmentStatus.CANCELLED).toList();
            BotReply.Builder b = BotReply.builder().line("📅 <b>" + NotificationTexts.day(day, l) + "</b> · " + list.size()
                    + pick(l, " ta qabul", " приём(ов)", " visits")).line("");
            if (list.isEmpty()) b.line(pick(l, "Qabul yo'q.", "Приёмов нет.", "No visits."));
            for (Appointment a : list) {
                String mark = switch (a.getStatus()) {
                    case COMPLETED -> "✅";
                    case NO_SHOW -> "🚫";
                    default -> a.getCalledAt() != null ? "🔔" : a.getCheckedInAt() != null ? "🟢" : "⏳";
                };
                b.line(mark + " " + a.getStartAt().format(HM) + " — " + h(a.getPersonName())
                        + (a.getServiceName() != null ? " · " + h(a.getServiceName()) : ""));
            }
            b.line("").line(pick(l, "🟢 keldi · 🔔 chaqirildi · ✅ yakunlandi · ⏳ kutilmoqda",
                    "🟢 пришёл · 🔔 вызван · ✅ завершён · ⏳ ожидается", "🟢 arrived · 🔔 called · ✅ done · ⏳ expected"));
            return b.row(act(pick(l, "🔄 Yangilash", "🔄 Обновить", "🔄 Refresh"), plusDays == 0 ? "dt" : "dn"),
                    act(plusDays == 0 ? pick(l, "📆 Ertaga", "📆 Завтра", "📆 Tomorrow") : pick(l, "📅 Bugun", "📅 Сегодня", "📅 Today"),
                            plusDays == 0 ? "dn" : "dt")).row(back(l)).build();
        });
    }

    private BotReply staffToday(User user) {
        String l = user.getLang();
        Role role = user.getRole();
        if (role != Role.ADMIN && role != Role.RECEPTIONIST && role != Role.CASHIER) return menu(user);
        LocalDate today = LocalDate.now(clock);
        LocalDateTime from = today.atStartOfDay();
        LocalDateTime to = from.plusDays(1);
        Map<String, Object> a = jdbc.queryForMap("""
                SELECT COUNT(*) FILTER (WHERE a.status <> 'CANCELLED') AS total,
                       COUNT(*) FILTER (WHERE a.checked_in_at IS NOT NULL AND a.called_at IS NULL AND a.status IN ('PENDING','CONFIRMED')) AS waiting,
                       COUNT(*) FILTER (WHERE a.status = 'COMPLETED') AS done,
                       COUNT(*) FILTER (WHERE a.status = 'NO_SHOW') AS noshow,
                       COUNT(*) FILTER (WHERE a.status = 'CANCELLED') AS cancelled
                FROM appointments a JOIN users u ON u.id = a.patient_id
                WHERE NOT u.demo AND a.start_at >= ? AND a.start_at < ?""", from, to);
        BotReply.Builder b = BotReply.builder()
                .line("📊 <b>" + NotificationTexts.day(today, l) + "</b>").line("")
                .line(pick(l, "Qabullar: <b>", "Приёмов: <b>", "Visits: <b>") + a.get("total") + "</b>")
                .line(pick(l, "  🟢 kutmoqda: ", "  🟢 ждут: ", "  🟢 waiting: ") + a.get("waiting"))
                .line(pick(l, "  ✅ yakunlandi: ", "  ✅ завершено: ", "  ✅ done: ") + a.get("done"))
                .line(pick(l, "  🚫 kelmadi: ", "  🚫 не пришли: ", "  🚫 no-show: ") + a.get("noshow")
                        + pick(l, " · bekor: ", " · отменено: ", " · cancelled: ") + a.get("cancelled"));
        var perms = uz.klinika.user.Permission.effective(role, user.getPermissions());
        boolean money = role == Role.ADMIN || perms.contains(uz.klinika.user.Permission.CASH)
                || perms.contains(uz.klinika.user.Permission.REPORTS);
        if (money) {
            BigDecimal revenue = jdbc.queryForObject("""
                    SELECT COALESCE(SUM(p.amount), 0) FROM payments p JOIN invoices i ON i.id = p.invoice_id
                    JOIN users u ON u.id = i.patient_id WHERE NOT u.demo AND p.paid_at >= ? AND p.paid_at < ?""",
                    BigDecimal.class, from, to);
            b.line("").line(pick(l, "💰 Tushum: <b>", "💰 Выручка: <b>", "💰 Revenue: <b>") + money(revenue, l) + "</b>");
        }
        if (role == Role.ADMIN) {
            Long newPatients = jdbc.queryForObject("SELECT COUNT(*) FROM users WHERE role = 'PATIENT' AND NOT demo AND created_at >= ?",
                    Long.class, from);
            long requests = changeRequests.countRealByStatus(RequestStatus.PENDING);
            long errors = errorLog.openCount();
            b.line(pick(l, "👤 Yangi bemorlar: ", "👤 Новых пациентов: ", "👤 New patients: ") + newPatients)
                    .line((requests > 0 ? "📝 " : "✔️ ") + pick(l, "Kutayotgan so'rovlar: ", "Запросы в ожидании: ", "Pending requests: ") + requests)
                    .line((errors > 0 ? "🛑 " : "✔️ ") + pick(l, "Ochiq xatolar: ", "Открытые ошибки: ", "Open errors: ") + errors);
        }
        b.row(act(pick(l, "🔄 Yangilash", "🔄 Обновить", "🔄 Refresh"), "st"));
        if (role == Role.ADMIN) {
            String admin = site("/admin");
            if (admin != null) b.row(link(pick(l, "Boshqaruv paneli", "Панель управления", "Admin panel"), admin));
        }
        return b.row(back(l)).build();
    }

    private BotReply labQueue(String l) {
        return read(() -> {
            var queue = orders.findLabQueue(false);
            BotReply.Builder b = BotReply.builder().line("🧪 <b>" + pick(l, "Tahlil navbati", "Очередь анализов", "Test queue")
                    + "</b> · " + queue.size()).line("");
            if (queue.isEmpty()) b.line(pick(l, "Navbat bo'sh 🎉", "Очередь пуста 🎉", "The queue is empty 🎉"));
            queue.stream().limit(12).map(uz.klinika.orders.OrderResponse::from).forEach(o ->
                    b.line("• " + h(o.patientName()) + " — " + h(o.title())));
            if (queue.size() > 12) b.line("…");
            String page = site("/lab");
            if (page != null) b.row(link(pick(l, "Laboratoriyani ochish", "Открыть лабораторию", "Open the lab page"), page));
            return b.row(act(pick(l, "🔄 Yangilash", "🔄 Обновить", "🔄 Refresh"), "lq"), back(l)).build();
        });
    }

    private BotReply stockAlerts(String l) {
        StockResponses.Alerts alerts = stock.alerts();
        BotReply.Builder b = BotReply.builder().line("📦 <b>" + pick(l, "Ombor holati", "Состояние склада", "Stock status") + "</b>").line("");
        if (alerts.low().isEmpty() && alerts.expiring().isEmpty()) {
            b.line(pick(l, "Hammasi joyida: kam qolgan yoki muddati o'tayotgan dori yo'q.",
                    "Всё в порядке: нет заканчивающихся или истекающих позиций.", "All good: nothing low or expiring."));
        }
        if (!alerts.low().isEmpty()) {
            b.line("⚠️ <b>" + pick(l, "Kam qolgan", "Заканчивается", "Running low") + "</b>");
            alerts.low().stream().limit(10).forEach(i -> b.line("• " + h(i.name()) + ": " + i.available().stripTrailingZeros().toPlainString()
                    + " " + h(i.unit()) + " (min " + i.minQuantity().stripTrailingZeros().toPlainString() + ")"));
            b.line("");
        }
        if (!alerts.expiring().isEmpty()) {
            b.line("⏰ <b>" + pick(l, "Muddati yaqin", "Скоро истекает", "Expiring soon") + "</b>");
            alerts.expiring().stream().limit(10).forEach(x -> b.line("• " + h(x.itemName()) + " — " + x.expiresOn()));
        }
        String page = site("/reception/stock");
        if (page != null) b.row(link(pick(l, "Omborni ochish", "Открыть склад", "Open the stock page"), page));
        return b.row(act(pick(l, "🔄 Yangilash", "🔄 Обновить", "🔄 Refresh"), "sk"), back(l)).build();
    }

    // =====================================================================
    // Yordamchilar
    // =====================================================================

    /** Xizmatlar audit va ruxsatlar uchun "kim qilyapti"ni SecurityContext'dan oladi: bot ham shu foydalanuvchi nomidan ishlaydi. */
    private BotReply as(User user, Supplier<BotReply> action) {
        var auth = new UsernamePasswordAuthenticationToken(new CurrentUser(user.getId(), user.getEmail(), user.getRole()), null,
                List.of(new SimpleGrantedAuthority("ROLE_" + user.getRole().name())));
        SecurityContextHolder.getContext().setAuthentication(auth);
        try {
            return action.get();
        } finally {
            SecurityContextHolder.clearContext();
        }
    }

    private <T> T read(Supplier<T> work) {
        return readTx.execute(s -> work.get());
    }

    private BotReply.Button back(String l) {
        return act(pick(l, "⬅️ Menyu", "⬅️ Меню", "⬅️ Menu"), "m");
    }

    /** Saytdagi sahifa havolasi; faqat https manzilda (Telegram localhost havolalarini qabul qilmaydi). */
    private String site(String path) {
        String base = props.mail() == null ? null : props.mail().siteUrl();
        if (base == null || !base.startsWith("https://")) return null;
        return base.replaceAll("/+$", "") + path;
    }

    private static String money(BigDecimal v, String l) {
        String n = String.format("%,d", v.longValue()).replace(',', ' ');
        return n + pick(l, " so'm", " сум", " UZS");
    }

    static String lang(String tgLang) {
        if (tgLang == null) return "uz";
        String c = tgLang.toLowerCase();
        return c.startsWith("ru") ? "ru" : c.startsWith("en") ? "en" : "uz";
    }

    private static String pick(String l, String uz, String ru, String en) {
        return I18n.pick(l, uz, ru, en);
    }
}
