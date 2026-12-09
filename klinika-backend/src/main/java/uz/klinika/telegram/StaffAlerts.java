package uz.klinika.telegram;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import uz.klinika.common.I18n;
import uz.klinika.system.BackupStatusService;
import uz.klinika.user.Role;
import uz.klinika.user.User;
import uz.klinika.user.UserRepository;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Map;

/**
 * Xodimlarga Telegram xabarlari (16.6). Bemorlar avvaldan Telegram'da qabul, natija va eslatmalarni olardi;
 * endi Telegram'ni profilida ulagan xodimlar ham o'z ishiga oid muhim narsani darhol biladi:
 *  - shifokor: unga yangi qabul yozildi;
 *  - admin: shifokordan yangi so'rov, serverda yangi turdagi xato, zaxira nusxa olinmay qoldi.
 * Bot sozlanmagan (TELEGRAM_BOT_TOKEN bo'sh) yoki xodim ulamagan bo'lsa, hech narsa yuborilmaydi.
 * Demo akkauntlarga yuborilmaydi. Xabar yuborilmasa ham asosiy ish to'xtamaydi.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class StaffAlerts {

    private static final ZoneId ZONE = ZoneId.of("Asia/Tashkent");

    private final TelegramClient client;
    private final UserRepository userRepository;
    private final BackupStatusService backups;

    /** uz/ru/en matnlar: har bir admin o'z tilida oladi. */
    @Async
    public void admins(String uz, String ru, String en) {
        if (!client.configured()) return;
        for (User admin : userRepository.findByRoleAndTelegramChatIdIsNotNull(Role.ADMIN)) {
            if (admin.isEnabled() && !admin.isDemo()) send(admin, I18n.pick(admin.getLang(), uz, ru, en));
        }
    }

    @Async
    public void user(User user, String uz, String ru, String en) {
        if (!client.configured() || user == null || user.getTelegramChatId() == null || user.isDemo() || !user.isEnabled()) return;
        send(user, I18n.pick(user.getLang(), uz, ru, en));
    }

    /** Har kuni 09:10: oxirgi zaxira nusxa muvaffaqiyatsiz yoki 2 kundan eski bo'lsa, adminlar biladi. */
    @Scheduled(cron = "0 10 9 * * *", zone = "Asia/Tashkent")
    public void checkBackups() {
        if (!client.configured()) return;
        BackupStatusService.Overview o = backups.overview();
        if (!o.available()) return; // zaxira xizmati umuman ulanmagan (lokal ishlab chiqish)
        Map<String, Object> last = o.last();
        boolean ok = last != null && Boolean.TRUE.equals(last.get("ok")) && "ok".equals(last.get("restoreCheck"));
        LocalDateTime time = null;
        try {
            time = last == null || last.get("time") == null ? null : LocalDateTime.parse(String.valueOf(last.get("time")));
        } catch (RuntimeException ignored) { /* noto'g'ri format: eski deb hisoblanadi */ }
        boolean stale = time == null || time.isBefore(LocalDateTime.now(ZONE).minusDays(2));
        if (ok && !stale) return;
        admins("⚠️ Zaxira nusxa muammosi: oxirgi nusxa " + (ok ? "2 kundan eski" : "muvaffaqiyatsiz") + ". Saytda: Tizim bo'limi.",
                "⚠️ Проблема с резервной копией: последняя копия " + (ok ? "старше 2 дней" : "не удалась") + ". На сайте: раздел «Система».",
                "⚠️ Backup problem: the last backup " + (ok ? "is older than 2 days" : "failed") + ". See the System page.");
    }

    private void send(User user, String text) {
        try {
            client.sendMessage(user.getTelegramChatId(), text);
        } catch (RuntimeException e) {
            log.warn("Telegram xabari yuborilmadi (user #{}): {}", user.getId(), e.getMessage());
        }
    }
}
