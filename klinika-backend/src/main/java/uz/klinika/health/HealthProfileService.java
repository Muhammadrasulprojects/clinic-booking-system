package uz.klinika.health;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import uz.klinika.appointment.AppointmentRepository;
import uz.klinika.audit.AuditAction;
import uz.klinika.audit.AuditService;
import uz.klinika.common.NotFoundException;
import uz.klinika.common.World;
import uz.klinika.doctor.DoctorRepository;
import uz.klinika.family.FamilyMember;
import uz.klinika.family.FamilyMemberRepository;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
public class HealthProfileService {

    private final HealthProfileRepository repository;
    private final FamilyMemberRepository familyRepository;
    private final DoctorRepository doctorRepository;
    private final AppointmentRepository appointmentRepository;
    private final AuditService auditService;
    private final World world;
    private final Clock clock;

    /** Bemor o'zining (memberId == null) yoki oila a'zosining profilini ko'radi. */
    @Transactional(readOnly = true)
    public HealthDtos.Response get(Long ownerId, Long memberId) {
        FamilyMember member = member(ownerId, memberId);
        return repository.findPerson(ownerId, memberId).map(this::toResponse)
                .orElseGet(() -> HealthDtos.Response.empty(memberId, member != null ? member.getBirthDate() : null));
    }

    @Transactional
    public HealthDtos.Response save(Long ownerId, Long memberId, Long actorId, HealthDtos.Request req) {
        member(ownerId, memberId);
        return write(ownerId, memberId, actorId, req);
    }

    /** Shifokor ko'radi (16.4 dan istalgan shifokor). */
    @Transactional(readOnly = true)
    public HealthDtos.Response getForDoctor(Long doctorUserId, Long patientId, Long memberId) {
        checkDoctor(doctorUserId, patientId);
        return get(patientId, memberId);
    }

    /** Shifokor allergiya va surunkali kasalliklarni qabulda aniqlashtirishi mumkin. */
    @Transactional
    public HealthDtos.Response saveForDoctor(Long doctorUserId, Long patientId, Long memberId, HealthDtos.Request req) {
        checkDoctor(doctorUserId, patientId);
        member(patientId, memberId);
        return write(patientId, memberId, doctorUserId, req);
    }

    private HealthDtos.Response write(Long ownerId, Long memberId, Long actorId, HealthDtos.Request req) {
        HealthProfile h = repository.findPerson(ownerId, memberId).orElseGet(() -> {
            HealthProfile n = new HealthProfile();
            n.setOwnerId(ownerId);
            n.setFamilyMemberId(memberId);
            return n;
        });
        h.setBirthDate(req.birthDate());
        h.setGender(blank(req.gender()));
        h.setBloodGroup(blank(req.bloodGroup()));
        h.setRh(blank(req.rh()));
        h.setHeightCm(req.heightCm());
        h.setWeightKg(req.weightKg());
        h.setAllergies(blank(req.allergies()));
        h.setChronicConditions(blank(req.chronicConditions()));
        h.setCurrentMedications(blank(req.currentMedications()));
        h.setNotes(blank(req.notes()));
        h.setUpdatedBy(actorId);
        h.setUpdatedAt(LocalDateTime.now(clock));
        repository.save(h);
        auditService.log(AuditAction.HEALTH_PROFILE_UPDATED, "patient", ownerId, memberId == null ? null : "oila a'zosi #" + memberId);
        return toResponse(h);
    }

    private FamilyMember member(Long ownerId, Long memberId) {
        if (memberId == null) {
            return null;
        }
        return familyRepository.findByIdAndOwnerId(memberId, ownerId)
                .orElseThrow(() -> new NotFoundException("Oila a'zosi topilmadi"));
    }

    /** 16.4 dan: istalgan shifokor shu dunyodagi bemorning profilini ko'radi va aniqlashtiradi. */
    private void checkDoctor(Long doctorUserId, Long patientId) {
        doctorRepository.findByUserId(doctorUserId)
                .orElseThrow(() -> new NotFoundException("Shifokor profili topilmadi"));
        world.patient(patientId);
    }

    /** Xodim kartasi uchun: faqat o'qish. */
    @Transactional(readOnly = true)
    public HealthDtos.Response getForStaff(Long patientId, Long memberId) {
        world.patient(patientId);
        return get(patientId, memberId);
    }

    private HealthDtos.Response toResponse(HealthProfile h) {
        return new HealthDtos.Response(h.getFamilyMemberId(), h.getBirthDate(), h.getGender(), h.getBloodGroup(), h.getRh(),
                h.getHeightCm(), h.getWeightKg(), h.getAllergies(), h.getChronicConditions(), h.getCurrentMedications(),
                h.getNotes(), h.getUpdatedAt(), true);
    }

    private static String blank(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }
}
