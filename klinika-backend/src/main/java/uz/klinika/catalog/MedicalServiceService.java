package uz.klinika.catalog;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import uz.klinika.common.NotFoundException;
import uz.klinika.doctor.Doctor;
import uz.klinika.doctor.DoctorRepository;

import java.util.List;

@Service
@RequiredArgsConstructor
public class MedicalServiceService {

    private final MedicalServiceRepository serviceRepository;
    private final DoctorRepository doctorRepository;

    /** Bemorlar uchun: faqat faol xizmatlar. */
    @Transactional(readOnly = true)
    public List<ServiceResponse> activeForDoctor(Long doctorId) {
        return serviceRepository.findByDoctorIdAndActiveTrueOrderByIdAsc(doctorId).stream()
                .map(ServiceResponse::from).toList();
    }

    /** Admin uchun: o'chirilganlari bilan birga. */
    @Transactional(readOnly = true)
    public List<ServiceResponse> allForDoctor(Long doctorId) {
        return serviceRepository.findByDoctorIdOrderByIdAsc(doctorId).stream().map(ServiceResponse::from).toList();
    }

    @Transactional
    public ServiceResponse create(Long doctorId, ServiceRequest req) {
        Doctor doctor = doctorRepository.findById(doctorId)
                .orElseThrow(() -> new NotFoundException("Shifokor topilmadi"));
        MedicalService service = new MedicalService(doctor, req.name().trim(), req.durationMinutes(), req.price());
        return ServiceResponse.from(serviceRepository.save(service));
    }

    /** Narx yoki davomiylik o'zgarsa, eski qabullar o'zgarmaydi: ularda nom va narx nusxasi saqlangan. */
    @Transactional
    public ServiceResponse update(Long id, ServiceRequest req) {
        MedicalService service = get(id);
        service.setName(req.name().trim());
        service.setDurationMinutes(req.durationMinutes());
        service.setPrice(req.price());
        return ServiceResponse.from(service);
    }

    /** Xizmat o'chirilmaydi, yashiriladi: eski qabullar unga bog'langan. */
    @Transactional
    public ServiceResponse setActive(Long id, boolean active) {
        MedicalService service = get(id);
        service.setActive(active);
        return ServiceResponse.from(service);
    }

    private MedicalService get(Long id) {
        return serviceRepository.findById(id).orElseThrow(() -> new NotFoundException("Xizmat topilmadi"));
    }
}
