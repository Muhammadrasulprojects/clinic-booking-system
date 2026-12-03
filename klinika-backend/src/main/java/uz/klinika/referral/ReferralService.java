package uz.klinika.referral;

import uz.klinika.common.World;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import uz.klinika.appointment.Appointment;
import uz.klinika.appointment.AppointmentRepository;
import uz.klinika.appointment.AppointmentStatus;
import uz.klinika.audit.AuditAction;
import uz.klinika.audit.AuditService;
import uz.klinika.common.BadRequestException;
import uz.klinika.common.NotFoundException;
import uz.klinika.doctor.Doctor;
import uz.klinika.doctor.DoctorRepository;
import uz.klinika.notification.Notices;
import uz.klinika.specialty.Specialty;
import uz.klinika.specialty.SpecialtyRepository;

import java.sql.Timestamp;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Yo'llanma: shifokor bemorni boshqa mutaxassisga yo'naltiradi. Holat hisoblanadi: bemor yo'llanmadan keyin
 * shu mutaxassislikka (yoki ko'rsatilgan shifokorga) qabul olgan bo'lsa, "BOOKED". Shuning uchun
 * qabul olish jarayoniga aralashish shart emas.
 */
@Service
@RequiredArgsConstructor
public class ReferralService {

    private static final String SELECT = """
            SELECT r.id, r.appointment_id, r.patient_id, r.family_member_id,
                   COALESCE(fm.full_name, pu.full_name) AS person_name, pu.phone,
                   fu.full_name AS from_doctor, sp.id AS specialty_id, sp.name AS specialty,
                   td.id AS to_doctor_id, tu.full_name AS to_doctor, r.reason, r.urgent, r.created_at, r.cancelled_at,
                   (SELECT min(a.id) FROM appointments a JOIN doctors d ON d.id = a.doctor_id
                     WHERE a.patient_id = r.patient_id
                       AND a.family_member_id IS NOT DISTINCT FROM r.family_member_id
                       AND d.specialty_id = r.to_specialty_id
                       AND (r.to_doctor_id IS NULL OR a.doctor_id = r.to_doctor_id)
                       AND a.created_at >= r.created_at
                       AND a.status NOT IN ('CANCELLED', 'NO_SHOW')) AS booked_appointment_id
              FROM referrals r
              JOIN users pu ON pu.id = r.patient_id
              LEFT JOIN family_members fm ON fm.id = r.family_member_id
              JOIN doctors fd ON fd.id = r.from_doctor_id
              JOIN users fu ON fu.id = fd.user_id
              JOIN specialties sp ON sp.id = r.to_specialty_id
              LEFT JOIN doctors td ON td.id = r.to_doctor_id
              LEFT JOIN users tu ON tu.id = td.user_id
            """;

    private static final RowMapper<ReferralDtos.Response> MAPPER = (rs, i) -> {
        Timestamp cancelled = rs.getTimestamp("cancelled_at");
        long booked = rs.getLong("booked_appointment_id");
        boolean hasBooked = !rs.wasNull();
        String status = cancelled != null ? "CANCELLED" : hasBooked ? "BOOKED" : "OPEN";
        long fm = rs.getLong("family_member_id");
        Long familyMemberId = rs.wasNull() ? null : fm;
        long td = rs.getLong("to_doctor_id");
        Long toDoctorId = rs.wasNull() ? null : td;
        return new ReferralDtos.Response(rs.getLong("id"), rs.getLong("appointment_id"), rs.getLong("patient_id"),
                familyMemberId, rs.getString("person_name"), rs.getString("phone"), rs.getString("from_doctor"),
                rs.getLong("specialty_id"), rs.getString("specialty"), toDoctorId, rs.getString("to_doctor"),
                rs.getString("reason"), rs.getBoolean("urgent"), status, hasBooked ? booked : null,
                rs.getTimestamp("created_at").toLocalDateTime());
    };

    private final JdbcTemplate jdbc;
    private final World world;
    private final AppointmentRepository appointmentRepository;
    private final DoctorRepository doctorRepository;
    private final SpecialtyRepository specialtyRepository;
    private final AuditService auditService;
    private final ApplicationEventPublisher events;
    private final Clock clock;

    @Transactional
    public ReferralDtos.Response create(Long doctorUserId, Long appointmentId, ReferralDtos.CreateRequest req) {
        Appointment a = appointmentRepository.findWithDetailsById(appointmentId)
                .filter(x -> x.getDoctor().getUser().getId().equals(doctorUserId))
                .orElseThrow(() -> new NotFoundException("Qabul topilmadi"));
        if (a.getStatus() == AppointmentStatus.CANCELLED || a.getStatus() == AppointmentStatus.NO_SHOW) {
            throw new BadRequestException("Bekor qilingan yoki kelmagan qabul uchun yo'llanma berib bo'lmaydi");
        }
        Specialty specialty = specialtyRepository.findById(req.specialtyId())
                .orElseThrow(() -> new NotFoundException("Mutaxassislik topilmadi"));
        Doctor to = null;
        if (req.doctorId() != null) {
            to = doctorRepository.findById(req.doctorId()).orElseThrow(() -> new NotFoundException("Shifokor topilmadi"));
            if (!to.getSpecialty().getId().equals(specialty.getId())) {
                throw new BadRequestException("Tanlangan shifokor bu mutaxassislikda emas");
            }
        }
        Long id = jdbc.queryForObject("""
                INSERT INTO referrals (appointment_id, patient_id, family_member_id, from_doctor_id, to_specialty_id,
                                       to_doctor_id, reason, urgent, created_at)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?) RETURNING id
                """, Long.class, a.getId(), a.getPatient().getId(), a.getFamilyMemberId(), a.getDoctor().getId(),
                specialty.getId(), to != null ? to.getId() : null, req.reason().trim(), req.urgent(),
                Timestamp.valueOf(LocalDateTime.now(clock)));
        auditService.log(AuditAction.REFERRAL_CREATED, "referral", id, specialty.getName());
        events.publishEvent(Notices.referral(a.getPatient(), a.getFamilyMemberId() != null ? a.getPersonName() : null,
                a.getDoctor().getUser().getFullName(), specialty.getName(), req.reason().trim()));
        return one(id);
    }

    @Transactional(readOnly = true)
    public List<ReferralDtos.Response> forAppointment(Long doctorUserId, Long appointmentId) {
        Appointment a = appointmentRepository.findWithDetailsById(appointmentId)
                .filter(x -> x.getDoctor().getUser().getId().equals(doctorUserId))
                .orElseThrow(() -> new NotFoundException("Qabul topilmadi"));
        return jdbc.query(SELECT + " WHERE r.appointment_id = ? ORDER BY r.created_at DESC", MAPPER, a.getId());
    }

    @Transactional
    public void cancel(Long doctorUserId, Long id) {
        int n = jdbc.update("""
                UPDATE referrals SET cancelled_at = ? WHERE id = ? AND cancelled_at IS NULL
                   AND from_doctor_id = (SELECT id FROM doctors WHERE user_id = ?)
                """, Timestamp.valueOf(LocalDateTime.now(clock)), id, doctorUserId);
        if (n == 0) {
            throw new NotFoundException("Yo'llanma topilmadi");
        }
    }

    @Transactional(readOnly = true)
    public List<ReferralDtos.Response> mine(Long patientId) {
        return jdbc.query(SELECT + " WHERE r.patient_id = ? AND r.cancelled_at IS NULL AND r.created_at > now() - interval '180 days' ORDER BY r.created_at DESC",
                MAPPER, patientId);
    }

    /** Registratura: hali qabulga yozilmagan yo'llanmalar (bemorga qo'ng'iroq qilish uchun). */
    @Transactional(readOnly = true)
    public List<ReferralDtos.Response> openForReception() {
        return jdbc.query(SELECT + " WHERE r.cancelled_at IS NULL AND r.created_at > now() - interval '60 days'"
                        + " AND r.patient_id IN (SELECT id FROM users WHERE demo = ?)"
                        + " ORDER BY r.urgent DESC, r.created_at DESC LIMIT 300",
                MAPPER, world.demo()).stream().filter(r -> "OPEN".equals(r.status())).toList();
    }

    private ReferralDtos.Response one(Long id) {
        return jdbc.queryForObject(SELECT + " WHERE r.id = ?", MAPPER, id);
    }
}
