package uz.klinika.telegram;

import uz.klinika.common.DemoGuard;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import uz.klinika.appointment.Appointment;
import uz.klinika.appointment.AppointmentRepository;
import uz.klinika.common.BadRequestException;
import uz.klinika.common.NotFoundException;
import uz.klinika.common.I18n;
import uz.klinika.common.PageRequests;
import uz.klinika.notification.NotificationTexts;
import uz.klinika.user.User;
import uz.klinika.user.UserRepository;

import java.security.SecureRandom;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;

/**
 * Akkauntni Telegram bilan bog'lash.
 * 1) Sayt bir martalik kod yaratadi va https://t.me/<bot>?start=<kod> havolasini beradi.
 * 2) Foydalanuvchi havolani ochib "Start" bosadi, bot /start <kod> xabarini oladi.
 * 3) Kod bo'yicha foydalanuvchi topiladi va chat raqami saqlanadi.
 * Shunda bot kimga yozayotganini aniq biladi, foydalanuvchidan parol so'ralmaydi.
 */
@Service
@RequiredArgsConstructor
public class TelegramService {

    private static final int CODE_MINUTES = 15;
    private static final int LIST_LIMIT = 5;
    private static final SecureRandom RANDOM = new SecureRandom();

    private final UserRepository userRepository;
    private final AppointmentRepository appointmentRepository;
    private final TelegramClient bot;
    private final Clock clock;

    @Transactional(readOnly = true)
    public TelegramStatus status(Long userId) {
        return new TelegramStatus(bot.username() != null, load(userId).getTelegramChatId() != null, bot.username(), null);
    }

    @Transactional
    public TelegramStatus createLink(Long userId) {
        if (bot.username() == null) {
            throw new BadRequestException("Telegram bot hozircha sozlanmagan");
        }
        User user = load(userId);
        DemoGuard.deny(user);
        byte[] bytes = new byte[16];
        RANDOM.nextBytes(bytes);
        String code = HexFormat.of().formatHex(bytes);
        user.setTelegramLinkCode(code);
        user.setTelegramLinkExpiresAt(LocalDateTime.now(clock).plusMinutes(CODE_MINUTES));
        return new TelegramStatus(true, user.getTelegramChatId() != null, bot.username(),
                "https://t.me/" + bot.username() + "?start=" + code);
    }

    @Transactional
    public void unlink(Long userId) {
        load(userId).setTelegramChatId(null);
    }

    // ---------- bot tomonidan chaqiriladi ----------

    /** Kod to'g'ri va muddati o'tmagan bo'lsa, chatni akkauntga bog'laydi va javob matnini qaytaradi. */
    @Transactional
    public String linkByCode(String code, long chatId) {
        Optional<User> found = userRepository.findByTelegramLinkCode(code)
                .filter(u -> u.getTelegramLinkExpiresAt() != null
                        && u.getTelegramLinkExpiresAt().isAfter(LocalDateTime.now(clock)));
        if (found.isEmpty()) {
            return "Havola eskirgan yoki noto'g'ri. Saytdagi profilingizdan yangi havola oling.\n\n"
                    + "Ссылка устарела или неверна. Получите новую в профиле на сайте.\n\n"
                    + "The link has expired or is invalid. Get a new one in your profile on the website.";
        }
        // Bu chat avval boshqa akkauntga ulangan bo'lsa, eski bog'lanish uziladi (ustun UNIQUE)
        userRepository.findByTelegramChatId(chatId).ifPresent(old -> old.setTelegramChatId(null));
        userRepository.flush();

        User user = found.get();
        user.setTelegramChatId(chatId);
        user.setTelegramLinkCode(null);
        user.setTelegramLinkExpiresAt(null);
        return I18n.pick(user.getLang(),
                "Tayyor, " + user.getFullName() + "! Endi qabul tasdiqlari va eslatmalar shu yerga keladi.\n\n"
                        + "/qabullar — yaqin qabullar\n/uzish — xabarnomalarni o'chirish",
                "Готово, " + user.getFullName() + "! Теперь подтверждения и напоминания о приёмах будут приходить сюда.\n\n"
                        + "/qabullar — ближайшие приёмы\n/uzish — отключить уведомления",
                "Done, " + user.getFullName() + "! Appointment confirmations and reminders will now come here.\n\n"
                        + "/qabullar — upcoming appointments\n/uzish — turn off notifications");
    }

    @Transactional
    public String unlinkByChat(long chatId) {
        Optional<User> user = userRepository.findByTelegramChatId(chatId);
        if (user.isEmpty()) return notLinked();
        String l = user.get().getLang();
        user.get().setTelegramChatId(null);
        return I18n.pick(l, "Xabarnomalar o'chirildi. Qayta ulash uchun saytdagi profilingizga kiring.",
                "Уведомления отключены. Подключить снова можно в профиле на сайте.",
                "Notifications are off. To reconnect, go to your profile on the website.");
    }

    @Transactional(readOnly = true)
    public String upcomingText(long chatId) {
        Optional<User> found = userRepository.findByTelegramChatId(chatId);
        if (found.isEmpty()) return notLinked();
        User user = found.get();
        String l = user.getLang();
        List<Appointment> list = appointmentRepository.findByPatientIdAndStartAtGreaterThanEqual(
                        user.getId(), LocalDateTime.now(clock), PageRequests.of(0, 20, Sort.by("startAt").ascending()))
                .getContent().stream()
                .filter(a -> a.getStatus().isActive())
                .limit(LIST_LIMIT)
                .toList();
        if (list.isEmpty()) {
            return I18n.pick(l, "Sizda kelgusi qabullar yo'q.", "У вас нет предстоящих приёмов.", "You have no upcoming appointments.");
        }
        StringBuilder sb = new StringBuilder(I18n.pick(l, "Yaqin qabullaringiz:\n", "Ближайшие приёмы:\n", "Upcoming appointments:\n"));
        for (Appointment a : list) {
            sb.append("\n• ").append(NotificationTexts.when(a.getStartAt(), user.getLang()))
                    .append(" — ").append(a.getDoctor().getUser().getFullName())
                    .append(" (").append(NotificationTexts.specialty(a.getDoctor().getSpecialty().getName(), l)).append(")");
            if (a.getFamilyMember() != null) {
                sb.append(", ").append(a.getFamilyMember().getFullName());
            }
        }
        return sb.toString();
    }

    public String help(long chatId) {
        return "BaxaMed klinikasi boti.\n"
                + "/qabullar — yaqin qabullar / ближайшие приёмы / upcoming appointments\n"
                + "/uzish — xabarnomalarni o'chirish / отключить уведомления / turn off notifications\n\n"
                + "Ulash uchun saytdagi profilingizda \"Telegramni ulash\" tugmasini bosing.\n"
                + "Чтобы подключить, нажмите «Подключить Telegram» в профиле на сайте.\n"
                + "To connect, press \"Connect Telegram\" in your profile on the website.";
    }

    private static String notLinked() {
        return "Bu chat hali akkauntga ulanmagan. Saytdagi profilingizda \"Telegramni ulash\" tugmasini bosing.\n\n"
                + "Этот чат ещё не подключён. Нажмите «Подключить Telegram» в профиле на сайте.\n\n"
                + "This chat is not connected yet. Press \"Connect Telegram\" in your profile on the website.";
    }

    private User load(Long id) {
        return userRepository.findById(id).orElseThrow(() -> new NotFoundException("Foydalanuvchi topilmadi"));
    }
}
