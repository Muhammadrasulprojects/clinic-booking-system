package uz.klinika.orders;

import uz.klinika.common.World;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import uz.klinika.appointment.Appointment;
import uz.klinika.appointment.AppointmentRepository;
import uz.klinika.appointment.AppointmentStatus;
import uz.klinika.audit.AuditAction;
import uz.klinika.audit.AuditService;
import uz.klinika.common.BadRequestException;
import uz.klinika.common.NotFoundException;
import uz.klinika.doctor.Doctor;
import uz.klinika.doctor.DoctorRepository;
import uz.klinika.lab.LabResultService;
import uz.klinika.notification.Notices;
import uz.klinika.specialty.Specialty;
import uz.klinika.specialty.SpecialtyRepository;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Tahlil buyurtmasi va yo'llanma.
 * Shifokor buyurtma beradi -> laborant bajaradi va natija faylini yuklaydi -> bemorga xabar ketadi,
 * natija shifokorning bemor tarixida ko'rinadi. Yo'llanma bemorga ko'rsatiladi, u mutaxassisni tanlab yoziladi.
 */
@Service
@RequiredArgsConstructor
public class OrderService {

    private final OrderRepository orderRepository;
    private final World world;
    private final AppointmentRepository appointmentRepository;
    private final DoctorRepository doctorRepository;
    private final SpecialtyRepository specialtyRepository;
    private final LabResultService labResultService;
    private final AuditService auditService;
    private final ApplicationEventPublisher events;
    private final Clock clock;

    // ===================== shifokor =====================

    @Transactional
    public OrderResponse create(Long doctorUserId, Long appointmentId, OrderRequest req) {
        Doctor doctor = doctorByUser(doctorUserId);
        Appointment a = appointmentRepository.findWithDetailsById(appointmentId)
                .filter(x -> x.getDoctor().getId().equals(doctor.getId()))
                .orElseThrow(() -> new NotFoundException("Qabul topilmadi"));
        if (a.getStatus() == AppointmentStatus.CANCELLED || a.getStatus() == AppointmentStatus.NO_SHOW) {
            throw new BadRequestException("Bekor qilingan yoki kelmagan qabulga buyurtma berib bo'lmaydi");
        }
        Specialty target = null;
        if (req.kind() == OrderKind.REFERRAL) {
            if (req.targetSpecialtyId() == null) {
                throw new BadRequestException("Yo'llanma uchun mutaxassislikni tanlang");
            }
            target = specialtyRepository.findById(req.targetSpecialtyId())
                    .orElseThrow(() -> new NotFoundException("Mutaxassislik topilmadi"));
        }
        ClinicalOrder o = new ClinicalOrder();
        o.setKind(req.kind());
        o.setAppointment(a);
        o.setPatient(a.getPatient());
        o.setFamilyMember(a.getFamilyMember());
        o.setDoctor(doctor);
        o.setTitle(req.title().trim());
        o.setNote(req.note() == null || req.note().isBlank() ? null : req.note().trim());
        o.setTargetSpecialty(target);
        o.setStatus(OrderStatus.ORDERED);
        orderRepository.save(o);
        auditService.log(AuditAction.ORDER_CREATED, "order", o.getId(), req.kind() + ", qabul #" + a.getId());
        return OrderResponse.from(o);
    }

    @Transactional(readOnly = true)
    public List<OrderResponse> forAppointment(Long doctorUserId, Long appointmentId) {
        Doctor doctor = doctorByUser(doctorUserId);
        return orderRepository.findForAppointment(appointmentId).stream()
                .filter(o -> o.getDoctor().getId().equals(doctor.getId()))
                .map(OrderResponse::from).toList();
    }

    /** Faqat laborant hali boshlamagan buyurtmani yoki yo'llanmani bekor qilish mumkin. */
    @Transactional
    public OrderResponse cancel(Long doctorUserId, Long orderId) {
        Doctor doctor = doctorByUser(doctorUserId);
        ClinicalOrder o = orderRepository.findDetailedById(orderId)
                .filter(x -> x.getDoctor().getId().equals(doctor.getId()))
                .orElseThrow(() -> new NotFoundException("Buyurtma topilmadi"));
        if (o.getStatus() != OrderStatus.ORDERED) {
            throw new BadRequestException("Bu buyurtmani endi bekor qilib bo'lmaydi");
        }
        o.setStatus(OrderStatus.CANCELLED);
        o.setCancelledAt(LocalDateTime.now(clock));
        o.setCancelledBy(doctorUserId);
        auditService.log(AuditAction.ORDER_CANCELLED, "order", o.getId(), null);
        return OrderResponse.from(o);
    }

    // ===================== bemor =====================

    @Transactional(readOnly = true)
    public List<OrderResponse> mine(Long patientId) {
        return orderRepository.findForPatient(patientId).stream()
                // Shifokor bekor qilgani ko'rsatilmaydi; laboratoriya sababi bilan bekor qilgani ko'rinadi (16.11)
                .filter(o -> o.getStatus() != OrderStatus.CANCELLED || o.getCancelReason() != null)
                .map(OrderResponse::from).toList();
    }

    // ===================== laborant =====================

    @Transactional(readOnly = true)
    public List<OrderResponse> labQueue() {
        return orderRepository.findLabQueue(world.demo()).stream().map(OrderResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public List<OrderResponse> labDone() {
        return orderRepository.findLabDone(world.demo(), PageRequest.of(0, 50)).stream().map(OrderResponse::from).toList();
    }

    @Transactional
    public OrderResponse start(Long laborantId, Long orderId) {
        ClinicalOrder o = openLabOrder(orderId);
        if (o.getStatus() == OrderStatus.ORDERED) {
            o.setStatus(OrderStatus.IN_PROGRESS);
            o.setHandledBy(laborantId);
        }
        return OrderResponse.from(o);
    }

    /**
     * 16.11: laborant buyurtmani bekor qiladi (namuna yaroqsiz, bemor kelmadi, takroriy buyurtma va h.k.).
     * Faqat yopilmagan buyurtma; sabab majburiy. Bemorga sababi bilan xabar ketadi, shifokor ro'yxatida ham ko'rinadi.
     */
    @Transactional
    public OrderResponse labCancel(Long laborantId, Long orderId, String reason) {
        String why = reason == null ? "" : reason.trim();
        if (why.length() < 3) {
            throw new BadRequestException("Bekor qilish sababini yozing");
        }
        ClinicalOrder o = openLabOrder(orderId);
        o.setStatus(OrderStatus.CANCELLED);
        o.setCancelReason(why.length() > 300 ? why.substring(0, 300) : why);
        o.setCancelledAt(LocalDateTime.now(clock));
        o.setCancelledBy(laborantId);
        o.setHandledBy(laborantId);
        auditService.log(AuditAction.ORDER_CANCELLED, "order", o.getId(), "laborant: " + o.getCancelReason());
        events.publishEvent(Notices.labCancelled(o.getPatient(),
                o.getFamilyMember() == null ? null : o.getFamilyMember().getFullName(), o.getTitle(), o.getCancelReason()));
        return OrderResponse.from(o);
    }

    @Transactional(readOnly = true)
    public List<OrderResponse> labCancelled() {
        return orderRepository.findLabCancelled(world.demo(), PageRequest.of(0, 50)).stream().map(OrderResponse::from).toList();
    }

    /**
     * Natija faylini yuklaydi. finish=true bo'lsa buyurtma bajarilgan hisoblanadi va bemorga xabar ketadi;
     * false bo'lsa, shu buyurtmaga yana fayl qo'shish mumkin (masalan, bir nechta tahlil).
     */
    @Transactional
    public OrderResponse uploadResult(Long laborantId, Long orderId, String title, MultipartFile file, boolean finish) {
        // 16.12: yopilgan buyurtmaga ham (24 soat ichida) fayl qo'shish mumkin — masalan, unutilgan sahifa
        ClinicalOrder o = labOrderForValues(orderId);
        labResultService.uploadForOrder(laborantId, o, title, file);
        return settle(laborantId, o, finish);
    }

    /** Natija yuklangandan yoki qiymatlar kiritilgandan keyin: buyurtmani yopadi yoki "jarayonda" qoldiradi. */
    @Transactional
    public OrderResponse settle(Long laborantId, ClinicalOrder o, boolean finish) {
        if (o.getStatus() == OrderStatus.DONE) {
            // Yopilgan buyurtma natijasi tuzatildi: holat o'zgarmaydi, bemorga qayta xabar ketmaydi
            auditService.log(AuditAction.ORDER_COMPLETED, "order", o.getId(), "natijalar tuzatildi");
            return OrderResponse.from(o);
        }
        o.setHandledBy(laborantId);
        if (finish) {
            o.setStatus(OrderStatus.DONE);
            o.setDoneAt(LocalDateTime.now(clock));
            auditService.log(AuditAction.ORDER_COMPLETED, "order", o.getId(), null);
            events.publishEvent(Notices.labReady(o.getPatient(),
                    o.getFamilyMember() == null ? null : o.getFamilyMember().getFullName(), o.getTitle()));
        } else {
            o.setStatus(OrderStatus.IN_PROGRESS);
        }
        return OrderResponse.from(o);
    }

    // ===================== yordamchi =====================

    /** Yopilmagan tahlil buyurtmasini qaytaradi. */
    @Transactional(readOnly = true)
    public ClinicalOrder openLabOrder(Long orderId) {
        ClinicalOrder o = orderRepository.findDetailedById(orderId)
                .filter(x -> x.getKind() == OrderKind.LAB)
                .orElseThrow(() -> new NotFoundException("Buyurtma topilmadi"));
        world.check(o.getPatient());
        if (o.getStatus() == OrderStatus.DONE || o.getStatus() == OrderStatus.CANCELLED) {
            throw new BadRequestException("Bu buyurtma yopilgan");
        }
        return o;
    }

    /**
     * Qiymatlar jadvali uchun: ochiq buyurtma yoki yopilganiga {@value #FIX_HOURS} soat bo'lmagan buyurtma
     * (laborant xato kiritgan bo'lsa tuzatishi uchun).
     */
    @Transactional(readOnly = true)
    public ClinicalOrder labOrderForValues(Long orderId) {
        ClinicalOrder o = orderRepository.findDetailedById(orderId)
                .filter(x -> x.getKind() == OrderKind.LAB)
                .orElseThrow(() -> new NotFoundException("Buyurtma topilmadi"));
        world.check(o.getPatient());
        if (o.getStatus() == OrderStatus.CANCELLED) {
            throw new BadRequestException("Bu buyurtma bekor qilingan");
        }
        if (o.getStatus() == OrderStatus.DONE
                && (o.getDoneAt() == null || o.getDoneAt().plusHours(FIX_HOURS).isBefore(LocalDateTime.now(clock)))) {
            throw new BadRequestException("Natijani faqat 24 soat ichida tuzatish mumkin");
        }
        return o;
    }

    /** Ko'rish uchun (holatidan qat'i nazar): faqat shu dunyodagi tahlil buyurtmasi. */
    @Transactional(readOnly = true)
    public ClinicalOrder labOrderForView(Long orderId) {
        ClinicalOrder o = orderRepository.findDetailedById(orderId)
                .filter(x -> x.getKind() == OrderKind.LAB)
                .orElseThrow(() -> new NotFoundException("Buyurtma topilmadi"));
        world.check(o.getPatient());
        return o;
    }

    /** Yopilgan tahlil natijasini laborant shu vaqt ichida tuzata oladi. */
    public static final int FIX_HOURS = 24;

    private Doctor doctorByUser(Long userId) {
        return doctorRepository.findByUserId(userId)
                .orElseThrow(() -> new NotFoundException("Shifokor profili topilmadi"));
    }
}
