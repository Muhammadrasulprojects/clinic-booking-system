package uz.klinika.crm;

import uz.klinika.common.World;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import uz.klinika.audit.AuditAction;
import uz.klinika.audit.AuditService;
import uz.klinika.common.BadRequestException;
import uz.klinika.common.I18n;
import uz.klinika.common.NotFoundException;
import uz.klinika.notification.Notices;
import uz.klinika.user.Role;
import uz.klinika.user.User;
import uz.klinika.user.UserRepository;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Date;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Bemorlar bilan ishlash: kim uzoq kelmagan, kimning tug'ilgan kuni yaqin, kim qayta qabulga kelmagan, kim kelmay qolgan,
 * kimda qarz bor. Ro'yxatlar har safar bazadan hisoblanadi (alohida sinxronlash yo'q), aloqa natijasi jurnalga yoziladi.
 */
@Service
@RequiredArgsConstructor
public class CrmService {

    /**
     * 16.12: TOMORROW — ertangi qabulini tasdiqlash uchun qo'ng'iroq; NEVER — ro'yxatdan o'tgan, lekin hali
     * birorta qabulga kelmagan va yozilmagan bemorlar.
     */
    public static final List<String> SEGMENTS = List.of("TOMORROW", "FOLLOWUP", "NOSHOW", "DEBT", "NEVER", "LAPSED", "BIRTHDAY", "NEW");
    private static final int LIMIT = 300;
    private static final DateTimeFormatter MD = DateTimeFormatter.ofPattern("MM-dd");
    private static final DateTimeFormatter DMY = DateTimeFormatter.ofPattern("dd.MM.yyyy");
    private static final DateTimeFormatter DM = DateTimeFormatter.ofPattern("dd.MM");
    /** "Yangi bemorlar": birinchi qabuli shu kunlar ichida bo'lganlar. */
    static final int NEW_DAYS = 30;
    /** Kelmay qolganlar va qayta qabul muddati o'tganlar shu kunlar ichida qidiriladi (eski yozuvlar ro'yxatni to'ldirmaydi). */
    static final int NOSHOW_DAYS = 30;
    static final int FOLLOWUP_DAYS = 90;
    /** "Yozilmaganlar": ro'yxatdan o'tganiga shu kundan oshmagan bemorlar (eski akkauntlar ro'yxatni to'ldirmaydi). */
    static final int NEVER_DAYS = 60;

    private final JdbcTemplate jdbc;
    private final World world;
    private final UserRepository userRepository;
    private final AuditService auditService;
    private final ApplicationEventPublisher events;
    private final Clock clock;

    @Transactional(readOnly = true)
    public CrmDtos.Summary summary(int lapsedDays) {
        Map<String, Integer> counts = new LinkedHashMap<>();
        for (String s : SEGMENTS) {
            counts.put(s, segment(s, lapsedDays, false).size());
        }
        return new CrmDtos.Summary(counts);
    }

    /** Faqat hali ishlanmagan bemorlar. */
    @Transactional(readOnly = true)
    public List<CrmDtos.Row> segment(String key, int lapsedDays) {
        return segment(key, lapsedDays, false);
    }

    /**
     * Ro'yxat qoidasi (oddiy): bemor ro'yxatga sabab paydo bo'lganda tushadi va shu sabab bo'yicha natija
     * yozilgach yo'qoladi. "Javob bermadi" bo'lsa ro'yxatda qoladi. "Qachon qayta bog'lanish" sanasi
     * berilgan bo'lsa, o'sha kuni yana chiqadi. Yangi sabab (yangi qarz, yangi kelmay qolish) — yana ro'yxatda.
     * withDone=true: ishlanganlar ham (done=true belgisi bilan) qaytadi.
     */
    @Transactional(readOnly = true)
    public List<CrmDtos.Row> segment(String key, int lapsedDays, boolean withDone) {
        LocalDate today = LocalDate.now(clock);
        // Har bir ichki so'rov ustunlari: id, full_name, phone, tg, last_visit, visits,
        // ev_date (sabab sanasi), ev_num (son: qarz), ev_who (shifokor yoki oila a'zosi), trigger_at, sort_key
        String inner;
        Object[] args;
        switch (key) {
            case "LAPSED" -> {
                inner = """
                    SELECT u.id, u.full_name, u.phone, u.telegram_chat_id IS NOT NULL AS tg, v.last_visit, v.visits,
                           CAST(v.last_visit AS date) AS ev_date, NULL::numeric AS ev_num, NULL AS ev_who,
                           v.last_visit AS trigger_at, -extract(epoch FROM v.last_visit) AS sort_key
                      FROM users u
                      JOIN (%s) v ON v.patient_id = u.id
                     WHERE u.role = 'PATIENT' AND u.enabled AND v.last_visit < ?
                       AND NOT EXISTS (SELECT 1 FROM appointments a WHERE a.patient_id = u.id
                                          AND a.status IN ('PENDING', 'CONFIRMED') AND a.start_at >= ?)
                    """.formatted(VISITS);
                args = new Object[]{Timestamp.valueOf(today.minusDays(lapsedDays).atStartOfDay()), Timestamp.valueOf(LocalDateTime.now(clock))};
            }
            case "NEW" -> {
                inner = """
                    SELECT u.id, u.full_name, u.phone, u.telegram_chat_id IS NOT NULL AS tg, v.last_visit, v.visits,
                           CAST(v.last_visit AS date) AS ev_date, NULL::numeric AS ev_num, NULL AS ev_who,
                           v.last_visit AS trigger_at, -extract(epoch FROM v.last_visit) AS sort_key
                      FROM users u
                      JOIN (%s) v ON v.patient_id = u.id
                     WHERE u.role = 'PATIENT' AND u.enabled AND v.visits = 1 AND v.last_visit >= ?
                    """.formatted(VISITS);
                args = new Object[]{Timestamp.valueOf(today.minusDays(NEW_DAYS).atStartOfDay())};
            }
            case "FOLLOWUP" -> {
                // Bir bemorda bir nechta tavsiya bo'lsa — eng so'nggisi (ro'yxatda bemor bir marta chiqadi)
                inner = """
                    SELECT DISTINCT ON (u.id) u.id, u.full_name, u.phone, u.telegram_chat_id IS NOT NULL AS tg, v.last_visit,
                           COALESCE(v.visits, 0) AS visits, f.due_date AS ev_date, NULL::numeric AS ev_num,
                           du.full_name || COALESCE(' · ' || fm.full_name, '') AS ev_who,
                           f.created_at AS trigger_at, -extract(epoch FROM f.due_date) AS sort_key
                      FROM follow_ups f
                      JOIN users u ON u.id = f.patient_id
                      JOIN doctors d ON d.id = f.doctor_id JOIN users du ON du.id = d.user_id
                      LEFT JOIN family_members fm ON fm.id = f.family_member_id
                      LEFT JOIN (%s) v ON v.patient_id = u.id
                     WHERE f.due_date < ? AND f.due_date >= ? AND u.enabled
                       AND NOT EXISTS (SELECT 1 FROM appointments a WHERE a.patient_id = f.patient_id
                                          AND a.family_member_id IS NOT DISTINCT FROM f.family_member_id
                                          AND a.created_at > f.created_at AND a.status NOT IN ('CANCELLED', 'NO_SHOW'))
                     ORDER BY u.id, f.due_date DESC
                    """.formatted(VISITS);
                args = new Object[]{Date.valueOf(today), Date.valueOf(today.minusDays(FOLLOWUP_DAYS))};
            }
            case "NOSHOW" -> {
                inner = """
                    SELECT u.id, u.full_name, u.phone, u.telegram_chat_id IS NOT NULL AS tg, v.last_visit, COALESCE(v.visits, 0) AS visits,
                           CAST(m.missed_at AS date) AS ev_date, NULL::numeric AS ev_num, NULL AS ev_who,
                           m.missed_at AS trigger_at, -extract(epoch FROM m.missed_at) AS sort_key
                      FROM (SELECT patient_id, max(start_at) AS missed_at FROM appointments
                             WHERE status = 'NO_SHOW' AND start_at >= ? GROUP BY patient_id) m
                      JOIN users u ON u.id = m.patient_id
                      LEFT JOIN (%s) v ON v.patient_id = u.id
                     WHERE u.enabled AND NOT EXISTS (SELECT 1 FROM appointments a WHERE a.patient_id = m.patient_id
                                                       AND a.start_at > m.missed_at AND a.status NOT IN ('CANCELLED', 'NO_SHOW'))
                    """.formatted(VISITS);
                args = new Object[]{Timestamp.valueOf(today.minusDays(NOSHOW_DAYS).atStartOfDay())};
            }
            case "DEBT" -> {
                inner = """
                    SELECT u.id, u.full_name, u.phone, u.telegram_chat_id IS NOT NULL AS tg, v.last_visit, COALESCE(v.visits, 0) AS visits,
                           CAST(d.since AS date) AS ev_date, d.debt AS ev_num, NULL AS ev_who,
                           d.latest AS trigger_at, -d.debt AS sort_key
                      FROM (SELECT patient_id, sum(amount - discount - paid) AS debt, min(created_at) AS since,
                                   max(created_at) AS latest FROM invoices
                             WHERE status IN ('UNPAID', 'PARTIAL') AND created_at < ? GROUP BY patient_id
                            HAVING sum(amount - discount - paid) > 0) d
                      JOIN users u ON u.id = d.patient_id
                      LEFT JOIN (%s) v ON v.patient_id = u.id
                     WHERE u.enabled
                    """.formatted(VISITS);
                args = new Object[]{Timestamp.valueOf(today.atStartOfDay())};
            }
            case "BIRTHDAY" -> {
                List<Object> list = new ArrayList<>();
                for (int i = 0; i < 8; i++) {
                    list.add(today.plusDays(i).format(MD));
                }
                String in = String.join(",", Collections.nCopies(list.size(), "?"));
                // Tartib: bugundan boshlab (yil oxiridan yanvarga o'tsa ham to'g'ri)
                inner = """
                    SELECT u.id, u.full_name, u.phone, u.telegram_chat_id IS NOT NULL AS tg, v.last_visit, COALESCE(v.visits, 0) AS visits,
                           b.birth_date AS ev_date, NULL::numeric AS ev_num, CASE WHEN b.own THEN NULL ELSE b.person END AS ev_who,
                           CAST(? AS timestamp) AS trigger_at,
                           CASE WHEN to_char(b.birth_date, 'MM-DD') >= ? THEN 0 ELSE 10000 END
                             + CAST(to_char(b.birth_date, 'MMDD') AS int) AS sort_key
                      FROM (SELECT hp.owner_id AS pid, o.full_name AS person, hp.birth_date, TRUE AS own FROM health_profiles hp
                              JOIN users o ON o.id = hp.owner_id WHERE hp.family_member_id IS NULL AND hp.birth_date IS NOT NULL
                            UNION ALL
                            SELECT fm.owner_id, fm.full_name, fm.birth_date, FALSE FROM family_members fm WHERE fm.birth_date IS NOT NULL) b
                      JOIN users u ON u.id = b.pid
                      LEFT JOIN (%s) v ON v.patient_id = u.id
                     WHERE u.enabled AND u.role = 'PATIENT' AND to_char(b.birth_date, 'MM-DD') IN (%s)
                    """.formatted(VISITS, in);
                list.add(0, today.format(MD));
                list.add(0, Timestamp.valueOf(today.minusDays(8).atStartOfDay()));
                args = list.toArray();
            }
            case "TOMORROW" -> {
                // Bir bemorning ertaga bir nechta qabuli bo'lsa — eng ertasi (qo'ng'iroq bitta)
                inner = """
                    SELECT DISTINCT ON (u.id) u.id, u.full_name, u.phone, u.telegram_chat_id IS NOT NULL AS tg, v.last_visit,
                           COALESCE(v.visits, 0) AS visits, CAST(a.start_at AS date) AS ev_date, NULL::numeric AS ev_num,
                           to_char(a.start_at, 'HH24:MI') || ' · ' || du.full_name || COALESCE(' · ' || fm.full_name, '') AS ev_who,
                           a.created_at AS trigger_at, extract(epoch FROM a.start_at) AS sort_key
                      FROM appointments a
                      JOIN users u ON u.id = a.patient_id
                      JOIN doctors d ON d.id = a.doctor_id JOIN users du ON du.id = d.user_id
                      LEFT JOIN family_members fm ON fm.id = a.family_member_id
                      LEFT JOIN (%s) v ON v.patient_id = u.id
                     WHERE a.start_at >= ? AND a.start_at < ? AND a.status IN ('PENDING', 'CONFIRMED') AND u.enabled
                     ORDER BY u.id, a.start_at
                    """.formatted(VISITS);
                args = new Object[]{Timestamp.valueOf(today.plusDays(1).atStartOfDay()), Timestamp.valueOf(today.plusDays(2).atStartOfDay())};
            }
            case "NEVER" -> {
                inner = """
                    SELECT u.id, u.full_name, u.phone, u.telegram_chat_id IS NOT NULL AS tg, NULL::timestamp AS last_visit,
                           0 AS visits, CAST(u.created_at AS date) AS ev_date, NULL::numeric AS ev_num, NULL AS ev_who,
                           u.created_at AS trigger_at, -extract(epoch FROM u.created_at) AS sort_key
                      FROM users u
                     WHERE u.role = 'PATIENT' AND u.enabled AND u.created_at >= ? AND u.created_at < ?
                       AND NOT EXISTS (SELECT 1 FROM appointments a WHERE a.patient_id = u.id
                                          AND (a.status = 'COMPLETED' OR (a.status IN ('PENDING', 'CONFIRMED') AND a.start_at >= ?)))
                    """;
                // Bugun ro'yxatdan o'tganlar hali o'zi yozilishga ulgurmagan bo'lishi mumkin: kechagacha
                args = new Object[]{Timestamp.valueOf(today.minusDays(NEVER_DAYS).atStartOfDay()), Timestamp.valueOf(today.atStartOfDay()),
                        Timestamp.valueOf(LocalDateTime.now(clock))};
            }
            default -> throw new BadRequestException("Noma'lum ro'yxat");
        }
        return rows(key, inner, args, withDone, today);
    }

    private static final String VISITS = """
            SELECT patient_id, max(start_at) AS last_visit, count(*) AS visits FROM appointments
             WHERE status = 'COMPLETED' GROUP BY patient_id""";

    /**
     * Ichki so'rovni shu ro'yxat bo'yicha oxirgi aloqa bilan o'raydi. Ishlangan (done) bemor: sabab paydo bo'lgandan
     * keyin shu ro'yxat bo'yicha natija yozilgan, natija "Javob bermadi" emas va qayta bog'lanish kuni hali kelmagan.
     */
    private List<CrmDtos.Row> rows(String key, String inner, Object[] args, boolean withDone, LocalDate today) {
        String sql = """
                SELECT * FROM (
                  SELECT s.*, lc.created_at AS lc_at, lc.outcome AS lc_outcome, lc.next_contact_on AS lc_next,
                         (h.outcome IS NOT NULL AND h.outcome <> 'NO_ANSWER'
                            AND (h.next_contact_on IS NULL OR h.next_contact_on > ?)) AS done
                    FROM (%s) s
                    JOIN users wu ON wu.id = s.id AND wu.demo = ?
                    LEFT JOIN LATERAL (SELECT created_at, outcome, next_contact_on FROM crm_contacts c
                                        WHERE c.patient_id = s.id ORDER BY created_at DESC LIMIT 1) lc ON TRUE
                    LEFT JOIN LATERAL (SELECT outcome, next_contact_on FROM crm_contacts c
                                        WHERE c.patient_id = s.id AND c.reason = ? AND c.created_at >= s.trigger_at
                                        ORDER BY created_at DESC LIMIT 1) h ON TRUE
                ) x %s
                ORDER BY x.done, x.sort_key LIMIT %d
                """.formatted(inner, withDone ? "" : "WHERE NOT x.done", LIMIT);
        // Parametrlar tartibi: bugun, ichki so'rov, dunyo (haqiqiy/demo bemorlar), ro'yxat kaliti
        Object[] all = new Object[args.length + 3];
        all[0] = Date.valueOf(today);
        System.arraycopy(args, 0, all, 1, args.length);
        all[all.length - 2] = world.demo();
        all[all.length - 1] = key;
        String lang = I18n.lang();
        return jdbc.query(sql, (rs, n) -> {
            Timestamp last = rs.getTimestamp("last_visit");
            Timestamp lc = rs.getTimestamp("lc_at");
            Date next = rs.getDate("lc_next");
            Date ev = rs.getDate("ev_date");
            String detail = detail(key, lang, ev == null ? null : ev.toLocalDate(), rs.getBigDecimal("ev_num"),
                    rs.getString("ev_who"), today);
            return new CrmDtos.Row(rs.getLong("id"), rs.getString("full_name"), rs.getString("phone"), rs.getBoolean("tg"),
                    detail, last == null ? null : last.toLocalDateTime().toLocalDate(), rs.getInt("visits"),
                    lc == null ? null : lc.toLocalDateTime(), rs.getString("lc_outcome"), next == null ? null : next.toLocalDate(),
                    rs.getBoolean("done"));
        }, all);
    }

    /** Ro'yxatdagi sabab matni, so'rov tilida. */
    static String detail(String key, String lang, LocalDate ev, BigDecimal num, String who, LocalDate today) {
        String date = ev == null ? "" : ev.format(DMY);
        return switch (key) {
            case "LAPSED" -> {
                long days = ev == null ? 0 : ChronoUnit.DAYS.between(ev, today);
                yield I18n.pick(lang, "Oxirgi qabul " + days + " kun oldin", "Последний приём " + days + " дн. назад",
                        "Last visit " + days + " days ago");
            }
            case "NEW" -> I18n.pick(lang, "Birinchi qabul: ", "Первый приём: ", "First visit: ") + date;
            case "TOMORROW" -> I18n.pick(lang, "Ertaga qabul: ", "Завтра приём: ", "Visit tomorrow: ") + (who == null ? date : who);
            case "NEVER" -> I18n.pick(lang, "Ro'yxatdan o'tgan: ", "Зарегистрирован: ", "Registered: ") + date
                    + I18n.pick(lang, ", hali qabulga yozilmagan", ", ещё не записан на приём", ", has not booked yet");
            case "FOLLOWUP" -> I18n.pick(lang, "Qayta qabul muddati: ", "Срок повторного приёма: ", "Follow-up due: ") + date
                    + (who == null ? "" : " (" + who + ")");
            case "NOSHOW" -> I18n.pick(lang, "Kelmagan: ", "Не пришёл: ", "Missed: ") + date;
            case "DEBT" -> I18n.pick(lang, "Qarz: ", "Долг: ", "Debt: ") + money(num, lang)
                    + I18n.pick(lang, " (" + date + " dan beri)", " (с " + date + ")", " (since " + date + ")");
            case "BIRTHDAY" -> (who == null ? "" : who + ": ")
                    + I18n.pick(lang, "tug'ilgan kun ", "день рождения ", "birthday ") + (ev == null ? "" : ev.format(DM));
            default -> "";
        };
    }

    private static String money(BigDecimal v, String lang) {
        String digits = v == null ? "0" : v.setScale(0, RoundingMode.HALF_UP).toPlainString();
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < digits.length(); i++) {
            if (i > 0 && (digits.length() - i) % 3 == 0 && digits.charAt(i - 1) != '-') sb.append(' ');
            sb.append(digits.charAt(i));
        }
        return sb + I18n.pick(lang, " so'm", " сум", " UZS");
    }

    // ---------- Aloqa jurnali ----------

    @Transactional
    public CrmDtos.Contact log(Long staffId, CrmDtos.ContactRequest req) {
        return insert(staffId, req.patientId(), req.channel(), req.outcome(), req.reason(), req.note(), req.nextContactOn());
    }

    @Transactional(readOnly = true)
    public List<CrmDtos.Contact> contacts(Long patientId) {
        userRepository.findById(patientId).ifPresent(world::check);
        return jdbc.query("SELECT * FROM crm_contacts WHERE patient_id = ? ORDER BY created_at DESC LIMIT 50", (rs, n) -> {
            Date next = rs.getDate("next_contact_on");
            return new CrmDtos.Contact(rs.getLong("id"), rs.getString("channel"), rs.getString("outcome"), rs.getString("reason"),
                    rs.getString("note"), next == null ? null : next.toLocalDate(), rs.getString("created_by_name"),
                    rs.getTimestamp("created_at").toLocalDateTime());
        }, patientId);
    }

    /** Bemorga Telegram orqali xabar yuboradi va aloqa jurnaliga yozadi. */
    @Transactional
    public CrmDtos.Contact sendMessage(Long staffId, CrmDtos.MessageRequest req) {
        User patient = userRepository.findById(req.patientId()).filter(u -> u.getRole() == Role.PATIENT)
                .orElseThrow(() -> new NotFoundException("Bemor topilmadi"));
        world.check(patient);
        if (patient.getTelegramChatId() == null) {
            throw new BadRequestException("Bemor Telegram'ni ulamagan: qo'ng'iroq qiling");
        }
        events.publishEvent(Notices.clinicMessage(patient, req.text().trim()));
        return insert(staffId, patient.getId(), "TELEGRAM", "NOTE", req.reason(), req.text().trim(), null);
    }

    private CrmDtos.Contact insert(Long staffId, Long patientId, String channel, String outcome, String reason, String note,
                                   LocalDate next) {
        User patient = userRepository.findById(patientId).filter(u -> u.getRole() == Role.PATIENT)
                .orElseThrow(() -> new NotFoundException("Bemor topilmadi"));
        world.check(patient);
        User staff = userRepository.findById(staffId).orElseThrow(() -> new NotFoundException("Foydalanuvchi topilmadi"));
        if (next != null && next.isBefore(LocalDate.now(clock))) {
            throw new BadRequestException("Keyingi aloqa sanasi o'tmishda bo'lishi mumkin emas");
        }
        LocalDateTime now = LocalDateTime.now(clock);
        Long id = jdbc.queryForObject("""
                INSERT INTO crm_contacts (patient_id, channel, outcome, reason, note, next_contact_on, created_by, created_by_name, created_at)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?) RETURNING id
                """, Long.class, patientId, channel, outcome, reason == null || reason.isBlank() ? null : reason,
                note == null || note.isBlank() ? null : note.trim(), next == null ? null : Date.valueOf(next), staffId,
                staff.getFullName(), Timestamp.valueOf(now));
        auditService.log(AuditAction.CRM_CONTACT, "patient", patientId, channel + "/" + outcome);
        return new CrmDtos.Contact(id, channel, outcome, reason, note, next, staff.getFullName(), now);
    }
}
