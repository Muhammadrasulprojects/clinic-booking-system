package uz.klinika.labvalue;

import uz.klinika.common.World;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import uz.klinika.appointment.AppointmentRepository;
import uz.klinika.common.BadRequestException;
import uz.klinika.common.NotFoundException;
import uz.klinika.doctor.DoctorRepository;
import uz.klinika.family.FamilyMemberRepository;
import uz.klinika.orders.ClinicalOrder;
import uz.klinika.orders.OrderResponse;
import uz.klinika.orders.OrderService;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Tahlil natijalari jadval ko'rinishida. Laborant ko'rsatkich, qiymat va normani kiritadi, "past/normal/yuqori"
 * belgisi tizimda hisoblanadi (qo'lda belgilanmaydi). Bemor va shifokor bir ko'rsatkichning vaqt bo'yicha
 * o'zgarishini (dinamikasini) ko'radi.
 */
@Service
@RequiredArgsConstructor
public class LabValueService {

    private final LabValueRepository repository;
    private final OrderService orderService;
    private final AppointmentRepository appointmentRepository;
    private final DoctorRepository doctorRepository;
    private final FamilyMemberRepository familyMemberRepository;
    private final World world;
    private final Clock clock;

    @Transactional
    public OrderResponse save(Long laborantId, Long orderId, LabValueDtos.SaveRequest req) {
        ClinicalOrder o = orderService.labOrderForValues(orderId);
        LocalDateTime now = LocalDateTime.now(clock);
        repository.deleteForOrder(orderId);
        int order = 0;
        for (LabValueDtos.Row r : req.values()) {
            String text = r.textValue() == null || r.textValue().isBlank() ? null : r.textValue().trim();
            if (r.value() == null && text == null) {
                throw new BadRequestException("\"" + r.name() + "\": qiymat kiritilmagan");
            }
            if (r.refMin() != null && r.refMax() != null && r.refMin().compareTo(r.refMax()) > 0) {
                throw new BadRequestException("\"" + r.name() + "\": norma chegarasi noto'g'ri");
            }
            LabValue v = new LabValue();
            v.setOrderId(o.getId());
            v.setAppointmentId(o.getAppointment().getId());
            v.setPatientId(o.getPatient().getId());
            v.setFamilyMemberId(o.getFamilyMember() == null ? null : o.getFamilyMember().getId());
            v.setName(r.name().trim());
            v.setValue(r.value());
            v.setTextValue(text);
            v.setUnit(r.unit() == null || r.unit().isBlank() ? null : r.unit().trim());
            v.setRefMin(r.refMin());
            v.setRefMax(r.refMax());
            v.setFlag(flag(r.value(), r.refMin(), r.refMax()));
            v.setSortOrder(order++);
            v.setMeasuredAt(now);
            repository.save(v);
        }
        return orderService.settle(laborantId, o, req.finish());
    }

    /** Normaga nisbatan holat. Norma yoki raqamli qiymat bo'lmasa, belgi qo'yilmaydi. */
    static LabFlag flag(BigDecimal value, BigDecimal min, BigDecimal max) {
        if (value == null || (min == null && max == null)) {
            return null;
        }
        if (min != null && value.compareTo(min) < 0) {
            return LabFlag.LOW;
        }
        if (max != null && value.compareTo(max) > 0) {
            return LabFlag.HIGH;
        }
        return LabFlag.NORMAL;
    }

    @Transactional(readOnly = true)
    public List<LabValueDtos.Response> forOrder(Long orderId) {
        orderService.labOrderForView(orderId); // boshqa dunyodagi buyurtma "topilmadi"
        return repository.findForOrder(orderId).stream().map(v -> toResponse(v, Map.of())).toList();
    }

    @Transactional(readOnly = true)
    public List<LabValueDtos.Response> mine(Long patientId) {
        return forPatient(patientId, null, false);
    }

    /** Shifokor (16.4 dan istalgani) bemorning natijalarini ko'radi. memberId — oila a'zosi (bo'sh = bemorning o'zi). */
    @Transactional(readOnly = true)
    public List<LabValueDtos.Response> forDoctor(Long doctorUserId, Long patientId, Long memberId) {
        doctorRepository.findByUserId(doctorUserId)
                .orElseThrow(() -> new NotFoundException("Shifokor profili topilmadi"));
        return forStaff(patientId, memberId);
    }

    /** Xodim kartasi uchun. */
    @Transactional(readOnly = true)
    public List<LabValueDtos.Response> forStaff(Long patientId, Long memberId) {
        world.patient(patientId);
        return forPatient(patientId, memberId, true);
    }

    private List<LabValueDtos.Response> forPatient(Long patientId, Long memberId, boolean filterMember) {
        Map<Long, String> names = new HashMap<>();
        familyMemberRepository.findByOwnerIdOrderByFullNameAsc(patientId)
                .forEach(m -> names.put(m.getId(), m.getFullName()));
        return repository.findForPatient(patientId).stream()
                .filter(v -> !filterMember || Objects.equals(v.getFamilyMemberId(), memberId))
                .map(v -> toResponse(v, names)).toList();
    }

    private static LabValueDtos.Response toResponse(LabValue v, Map<Long, String> names) {
        return new LabValueDtos.Response(v.getId(), v.getOrderId(), v.getAppointmentId(), v.getFamilyMemberId(),
                v.getFamilyMemberId() == null ? null : names.get(v.getFamilyMemberId()), v.getName(), v.getValue(),
                v.getTextValue(), v.getUnit(), v.getRefMin(), v.getRefMax(), v.getFlag(), v.getMeasuredAt());
    }
}
