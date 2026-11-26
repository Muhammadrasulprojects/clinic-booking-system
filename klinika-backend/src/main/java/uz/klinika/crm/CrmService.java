package uz.klinika.crm;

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

    public static final List<String> SEGMENTS = List.of("LAPSED", "FOLLOWUP", "NOSHOW", "DEBT", "BIRTHDAY", "NEW");
    private static final int LIMIT = 300;
    private static final DateTimeFormatter MD = DateTimeFormatter.ofPattern("MM-dd");

    private final JdbcTemplate jdbc;
    private final UserRepository userRepository;
    private final AuditService auditService;
    private final ApplicationEventPublisher events;
    private final Clock clock;

    @Transactional(readOnly = true)
    public CrmDtos.Summary summary(int lapsedDays) {
        Map<String, Integer> counts = new LinkedHashMap<>();
        for (String s : SEGMENTS) {
            counts.put(s, segment(s, lapsedDays).size());
        }
        return new CrmDtos.Summary(counts);
    }

    @Transactional(readOnly = true)
    public List<CrmDtos.Row> segment(String key, int lapsedDays) {
        LocalDate today = LocalDate.now(clock);
        return switch (key) {
            case "LAPSED" -> rows("""
                    SELECT u.id, u.full_name, u.phone, u.telegram_chat_id IS NOT NULL AS tg, v.last_visit, v.visits,
                           'Oxirgi qabul ' || (CAST(? AS date) - CAST(v.last_visit AS date)) || ' kun oldin' AS detail
                      FROM users u
                      JOIN (SELECT patient_id, max(start_at) AS last_visit, count(*) AS visits FROM appointments
                             WHERE status = 'COMPLETED' GROUP BY patient_id) v ON v.patient_id = u.id
                     WHERE u.role = 'PATIENT' AND u.enabled AND v.last_visit < ?
                       AND NOT EXISTS (SELECT 1 FROM appointments a WHERE a.patient_id = u.id
                                          AND a.status IN ('PENDING', 'CONFIRMED') AND a.start_at >= ?)
                     ORDER BY v.last_visit DESC
                    """, Date.valueOf(today), Timestamp.valueOf(today.minusDays(lapsedDays).atStartOfDay()),
                    Timestamp.valueOf(LocalDateTime.now(clock)));
            case "NEW" -> rows("""
                    SELECT u.id, u.full_name, u.phone, u.telegram_chat_id IS NOT NULL AS tg, v.last_visit, v.visits,
                           'Birinchi qabul: ' || to_char(v.last_visit, 'DD.MM.YYYY') AS detail
                      FROM users u
                      JOIN (SELECT patient_id, max(start_at) AS last_visit, count(*) AS visits FROM appointments
                             WHERE status = 'COMPLETED' GROUP BY patient_id) v ON v.patient_id = u.id
                     WHERE u.role = 'PATIENT' AND u.enabled AND v.visits = 1 AND v.last_visit >= ?
                     ORDER BY v.last_visit DESC
                    """, Timestamp.valueOf(today.minusDays(30).atStartOfDay()));
            case "FOLLOWUP" -> rows("""
                    SELECT u.id, u.full_name, u.phone, u.telegram_chat_id IS NOT NULL AS tg, v.last_visit, v.visits,
                           'Qayta qabul muddati: ' || to_char(f.due_date, 'DD.MM.YYYY') || ' (' || du.full_name || ')' AS detail
                      FROM follow_ups f
                      JOIN users u ON u.id = f.patient_id
                      JOIN doctors d ON d.id = f.doctor_id JOIN users du ON du.id = d.user_id
                      LEFT JOIN (SELECT patient_id, max(start_at) AS last_visit, count(*) AS visits FROM appointments
                                  WHERE status = 'COMPLETED' GROUP BY patient_id) v ON v.patient_id = u.id
                     WHERE f.due_date < ? AND u.enabled
                       AND NOT EXISTS (SELECT 1 FROM appointments a WHERE a.patient_id = f.patient_id
                                          AND a.family_member_id IS NOT DISTINCT FROM f.family_member_id
                                          AND a.created_at > f.created_at AND a.status NOT IN ('CANCELLED', 'NO_SHOW'))
                     ORDER BY f.due_date DESC
                    """, Date.valueOf(today));
            case "NOSHOW" -> rows("""
                    SELECT u.id, u.full_name, u.phone, u.telegram_chat_id IS NOT NULL AS tg, v.last_visit, COALESCE(v.visits, 0) AS visits,
                           'Kelmagan: ' || to_char(m.missed_at, 'DD.MM.YYYY') AS detail
                      FROM (SELECT patient_id, max(start_at) AS missed_at FROM appointments
                             WHERE status = 'NO_SHOW' AND start_at >= ? GROUP BY patient_id) m
                      JOIN users u ON u.id = m.patient_id
                      LEFT JOIN (SELECT patient_id, max(start_at) AS last_visit, count(*) AS visits FROM appointments
                                  WHERE status = 'COMPLETED' GROUP BY patient_id) v ON v.patient_id = u.id
                     WHERE u.enabled AND NOT EXISTS (SELECT 1 FROM appointments a WHERE a.patient_id = m.patient_id
                                                       AND a.start_at > m.missed_at AND a.status NOT IN ('CANCELLED', 'NO_SHOW'))
                     ORDER BY m.missed_at DESC
                    """, Timestamp.valueOf(today.minusDays(30).atStartOfDay()));
            case "DEBT" -> rows("""
                    SELECT u.id, u.full_name, u.phone, u.telegram_chat_id IS NOT NULL AS tg, v.last_visit, COALESCE(v.visits, 0) AS visits,
                           'Qarz: ' || replace(to_char(d.debt, 'FM999G999G999G999'), ',', ' ') || ' so''m' AS detail
                      FROM (SELECT patient_id, sum(amount - discount - paid) AS debt FROM invoices
                             WHERE status IN ('UNPAID', 'PARTIAL') AND created_at < ? GROUP BY patient_id
                            HAVING sum(amount - discount - paid) > 0) d
                      JOIN users u ON u.id = d.patient_id
                      LEFT JOIN (SELECT patient_id, max(start_at) AS last_visit, count(*) AS visits FROM appointments
                                  WHERE status = 'COMPLETED' GROUP BY patient_id) v ON v.patient_id = u.id
                     WHERE u.enabled ORDER BY d.debt DESC
                    """, Timestamp.valueOf(today.atStartOfDay()));
            case "BIRTHDAY" -> birthdays(today);
            default -> throw new BadRequestException("Noma'lum ro'yxat");
        };
    }

    private List<CrmDtos.Row> birthdays(LocalDate today) {
        List<String> days = new ArrayList<>();
        for (int i = 0; i < 8; i++) {
            days.add(today.plusDays(i).format(MD));
        }
        String in = String.join(",", Collections.nCopies(days.size(), "?"));
        return rows("""
                SELECT u.id, u.full_name, u.phone, u.telegram_chat_id IS NOT NULL AS tg, v.last_visit, COALESCE(v.visits, 0) AS visits,
                       b.person || ': tug''ilgan kun ' || to_char(b.birth_date, 'DD.MM') AS detail
                  FROM (SELECT hp.owner_id AS pid, o.full_name AS person, hp.birth_date FROM health_profiles hp
                          JOIN users o ON o.id = hp.owner_id WHERE hp.family_member_id IS NULL AND hp.birth_date IS NOT NULL
                        UNION ALL
                        SELECT fm.owner_id, fm.full_name, fm.birth_date FROM family_members fm WHERE fm.birth_date IS NOT NULL) b
                  JOIN users u ON u.id = b.pid
                  LEFT JOIN (SELECT patient_id, max(start_at) AS last_visit, count(*) AS visits FROM appointments
                              WHERE status = 'COMPLETED' GROUP BY patient_id) v ON v.patient_id = u.id
                 WHERE u.enabled AND u.role = 'PATIENT' AND to_char(b.birth_date, 'MM-DD') IN (""" + in + """
                ) ORDER BY to_char(b.birth_date, 'MM-DD')
                """, days.toArray());
    }

    /** Ichki so'rovni oxirgi aloqa ma'lumoti bilan o'rab, qatorlarga aylantiradi. */
    private List<CrmDtos.Row> rows(String inner, Object... args) {
        String sql = "SELECT s.*, lc.created_at AS lc_at, lc.outcome AS lc_outcome, lc.next_contact_on AS lc_next FROM (" + inner
                + ") s LEFT JOIN LATERAL (SELECT created_at, outcome, next_contact_on FROM crm_contacts c WHERE c.patient_id = s.id "
                + "ORDER BY created_at DESC LIMIT 1) lc ON TRUE LIMIT " + LIMIT;
        return jdbc.query(sql, (rs, n) -> {
            Timestamp last = rs.getTimestamp("last_visit");
            Timestamp lc = rs.getTimestamp("lc_at");
            Date next = rs.getDate("lc_next");
            return new CrmDtos.Row(rs.getLong("id"), rs.getString("full_name"), rs.getString("phone"), rs.getBoolean("tg"),
                    I18n.tr(rs.getString("detail")), last == null ? null : last.toLocalDateTime().toLocalDate(), rs.getInt("visits"),
                    lc == null ? null : lc.toLocalDateTime(), rs.getString("lc_outcome"), next == null ? null : next.toLocalDate());
        }, args);
    }

    // ---------- Aloqa jurnali ----------

    @Transactional
    public CrmDtos.Contact log(Long staffId, CrmDtos.ContactRequest req) {
        return insert(staffId, req.patientId(), req.channel(), req.outcome(), req.reason(), req.note(), req.nextContactOn());
    }

    @Transactional(readOnly = true)
    public List<CrmDtos.Contact> contacts(Long patientId) {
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
        if (patient.getTelegramChatId() == null) {
            throw new BadRequestException("Bemor Telegram'ni ulamagan: qo'ng'iroq qiling");
        }
        events.publishEvent(Notices.clinicMessage(patient, req.text().trim()));
        return insert(staffId, patient.getId(), "TELEGRAM", "NOTE", req.reason(), req.text().trim(), null);
    }

    private CrmDtos.Contact insert(Long staffId, Long patientId, String channel, String outcome, String reason, String note,
                                   LocalDate next) {
        userRepository.findById(patientId).filter(u -> u.getRole() == Role.PATIENT)
                .orElseThrow(() -> new NotFoundException("Bemor topilmadi"));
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
