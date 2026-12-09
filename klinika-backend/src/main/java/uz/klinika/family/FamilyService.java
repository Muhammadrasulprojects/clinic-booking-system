package uz.klinika.family;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import uz.klinika.appointment.AppointmentRepository;
import uz.klinika.common.BadRequestException;
import uz.klinika.common.ConflictException;
import uz.klinika.common.NotFoundException;
import uz.klinika.common.World;
import uz.klinika.user.UserRepository;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;

/** Oila a'zolari. Har bir amal faqat akkaunt egasining o'z ro'yxati ustida bajariladi. */
@Service
@RequiredArgsConstructor
public class FamilyService {

    private static final int MAX_MEMBERS = 10;
    private static final int MAX_AGE_YEARS = 120;

    private final FamilyMemberRepository familyRepository;
    private final UserRepository userRepository;
    private final AppointmentRepository appointmentRepository;
    private final World world;
    private final Clock clock;

    @Transactional(readOnly = true)
    public List<FamilyMemberResponse> list(Long ownerId) {
        return familyRepository.findByOwnerIdOrderByFullNameAsc(ownerId).stream()
                .map(FamilyMemberResponse::from).toList();
    }

    @Transactional
    public FamilyMemberResponse create(Long ownerId, FamilyMemberRequest req) {
        if (familyRepository.countByOwnerId(ownerId) >= MAX_MEMBERS) {
            throw new BadRequestException("Ko'pi bilan " + MAX_MEMBERS + " ta oila a'zosini qo'shish mumkin");
        }
        FamilyMember member = new FamilyMember(userRepository.getReferenceById(ownerId));
        apply(member, req);
        return FamilyMemberResponse.from(familyRepository.save(member));
    }

    @Transactional
    public FamilyMemberResponse update(Long ownerId, Long memberId, FamilyMemberRequest req) {
        FamilyMember member = getOwned(ownerId, memberId);
        apply(member, req);
        return FamilyMemberResponse.from(member);
    }

    /** Qabullari yoki tibbiy tarixi bor a'zo o'chirilmaydi: tarix egasiz qolmasligi kerak. */
    @Transactional
    public void delete(Long ownerId, Long memberId) {
        FamilyMember member = getOwned(ownerId, memberId);
        if (appointmentRepository.existsByFamilyMemberId(memberId)) {
            throw new ConflictException("Bu oila a'zosining qabullari bor, uni o'chirib bo'lmaydi");
        }
        familyRepository.delete(member);
    }

    // ===================== registratura (16.4) =====================
    // Bemor klinikaga bolasi yoki ota-onasi bilan keladi: registrator ularni bemor akkauntiga qo'shadi.
    // Qoidalar bemorning o'zi qo'shgandagi bilan bir xil (ko'pi bilan 10 ta, sana tekshiruvi).

    @Transactional(readOnly = true)
    public List<FamilyMemberResponse> listForStaff(Long patientId) {
        world.patient(patientId);
        return list(patientId);
    }

    @Transactional
    public FamilyMemberResponse createByStaff(Long patientId, FamilyMemberRequest req) {
        world.patient(patientId);
        return create(patientId, req);
    }

    @Transactional
    public FamilyMemberResponse updateByStaff(Long patientId, Long memberId, FamilyMemberRequest req) {
        world.patient(patientId);
        return update(patientId, memberId, req);
    }

    /** Boshqa birovning oila a'zosi so'ralsa ham "topilmadi": borligini oshkor qilmaymiz. */
    public FamilyMember getOwned(Long ownerId, Long memberId) {
        return familyRepository.findByIdAndOwnerId(memberId, ownerId)
                .orElseThrow(() -> new NotFoundException("Oila a'zosi topilmadi"));
    }

    private void apply(FamilyMember member, FamilyMemberRequest req) {
        if (req.birthDate().isBefore(LocalDate.now(clock).minusYears(MAX_AGE_YEARS))) {
            throw new BadRequestException("Tug'ilgan sana noto'g'ri");
        }
        member.setFullName(req.fullName().trim());
        member.setBirthDate(req.birthDate());
        member.setRelation(req.relation());
    }
}
