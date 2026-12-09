package uz.klinika.patientcard;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import uz.klinika.appointment.AppointmentRepository;
import uz.klinika.appointment.AppointmentResponse;
import uz.klinika.common.World;
import uz.klinika.family.FamilyService;
import uz.klinika.health.HealthProfileService;
import uz.klinika.lab.LabResultService;
import uz.klinika.labvalue.LabValueService;
import uz.klinika.record.RecordService;
import uz.klinika.user.AdminUserResponse;
import uz.klinika.user.User;

import java.util.Objects;

/**
 * Bemor kartasi barcha xodimlar uchun (shifokor, registrator, laborant, admin). Faqat o'qish;
 * har bir ochilish audit jurnaliga "tibbiy tarix ko'rildi" bo'lib yoziladi (kim, qaysi bemor).
 * Demo xodim faqat demo bemorni, haqiqiysi faqat haqiqiysini ochadi (World.patient).
 */
@Service
@RequiredArgsConstructor
public class PatientCardService {

    private final World world;
    private final FamilyService familyService;
    private final HealthProfileService healthService;
    private final RecordService recordService;
    private final LabResultService labResultService;
    private final LabValueService labValueService;
    private final AppointmentRepository appointmentRepository;

    @Transactional
    public PatientCard card(Long patientId, Long memberId) {
        User patient = world.patient(patientId);
        if (memberId != null) familyService.getOwned(patientId, memberId); // boshqa akkauntning a'zosi: "topilmadi"
        return new PatientCard(
                AdminUserResponse.from(patient),
                familyService.list(patientId),
                memberId,
                healthService.getForStaff(patientId, memberId),
                recordService.recordsForStaff(patientId, memberId), // jurnalga shu yerda yoziladi
                labResultService.listForStaff(patientId, memberId),
                labValueService.forStaff(patientId, memberId),
                appointmentRepository.findTop100ByPatientIdOrderByStartAtDesc(patientId).stream()
                        .filter(a -> Objects.equals(a.getFamilyMemberId(), memberId))
                        .map(AppointmentResponse::from).toList());
    }
}
