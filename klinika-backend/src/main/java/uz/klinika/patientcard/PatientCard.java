package uz.klinika.patientcard;

import uz.klinika.appointment.AppointmentResponse;
import uz.klinika.family.FamilyMemberResponse;
import uz.klinika.health.HealthDtos;
import uz.klinika.lab.LabResultResponse;
import uz.klinika.labvalue.LabValueDtos;
import uz.klinika.record.RecordResponse;
import uz.klinika.user.AdminUserResponse;

import java.util.List;

/**
 * Xodim ko'radigan bemor kartasi: akkaunt egasi, oila a'zolari va tanlangan kishining (memberId) tibbiy ma'lumoti.
 * memberId == null: akkaunt egasining o'zi.
 */
public record PatientCard(
        AdminUserResponse patient,
        List<FamilyMemberResponse> family,
        Long memberId,
        HealthDtos.Response health,
        List<RecordResponse> records,
        List<LabResultResponse> labResults,
        List<LabValueDtos.Response> labValues,
        List<AppointmentResponse> appointments
) {
}
