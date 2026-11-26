package uz.klinika.catalog;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import uz.klinika.audit.AuditAction;
import uz.klinika.audit.AuditService;
import uz.klinika.common.BadRequestException;
import uz.klinika.common.ConflictException;
import uz.klinika.common.NotFoundException;
import uz.klinika.doctor.Doctor;
import uz.klinika.doctor.DoctorRepository;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Xizmatlar katalogi. Ikki yo'l bir xil natija beradi:
 * - shifokor sahifasida xizmat qo'shish (MedicalServiceService) — katalogga nomi bo'yicha o'zi bog'lanadi;
 * - shu yerda xizmat yaratish va unga shifokorlarni ulash.
 * Shifokorni xizmatdan "chiqarish" yozuvni o'chirmaydi, yashiradi: eski qabullar va paketlar unga bog'langan.
 */
@Service
@RequiredArgsConstructor
public class ServiceCatalogService {

    private final ServiceCatalogRepository catalogRepository;
    private final MedicalServiceRepository serviceRepository;
    private final DoctorRepository doctorRepository;
    private final AuditService auditService;

    @Transactional(readOnly = true)
    public List<CatalogDtos.Entry> list() {
        List<ServiceCatalog> all = catalogRepository.findAllByOrderByNameAsc();
        Map<Long, List<MedicalService>> byCatalog = serviceRepository
                .findByCatalogIdIn(all.stream().map(ServiceCatalog::getId).toList()).stream()
                .collect(Collectors.groupingBy(MedicalService::getCatalogId));
        return all.stream().map(c -> toEntry(c, byCatalog.getOrDefault(c.getId(), List.of()))).toList();
    }

    @Transactional
    public CatalogDtos.Entry create(CatalogDtos.CreateRequest req) {
        String name = req.name().trim();
        catalogRepository.findByNameIgnoreCase(name).ifPresent(c -> {
            throw new ConflictException("Bunday nomli xizmat katalogda bor");
        });
        ServiceCatalog c = new ServiceCatalog();
        c.setName(name);
        c.setDurationMinutes(req.durationMinutes());
        c.setPrice(money(req.price()));
        catalogRepository.saveAndFlush(c); // trigger yangi shifokor yozuvlarini shu nom bo'yicha topsin
        if (req.doctorIds() != null) {
            for (Long doctorId : new LinkedHashSet<>(req.doctorIds())) attach(c, doctor(doctorId));
        }
        serviceRepository.flush();
        auditService.log(AuditAction.SERVICE_CATALOG_SAVED, "service_catalog", c.getId(), name);
        return get(c.getId());
    }

    /**
     * Nom va davomiylik hamma ulangan shifokorlarda yangilanadi. Narx: applyPrice bo'lsa hammada,
     * aks holda faqat katalogda (keyingi ulanadiganlar uchun). Eski qabullar o'z narxida qoladi.
     */
    @Transactional
    public CatalogDtos.Entry update(Long id, CatalogDtos.UpdateRequest req) {
        ServiceCatalog c = load(id);
        String name = req.name().trim();
        catalogRepository.findByNameIgnoreCase(name).ifPresent(other -> {
            if (!other.getId().equals(id)) throw new ConflictException("Bunday nomli xizmat katalogda bor");
        });
        c.setName(name);
        c.setDurationMinutes(req.durationMinutes());
        c.setPrice(money(req.price()));
        catalogRepository.flush(); // avval katalog nomi: trigger shifokor yozuvlarini shu yozuvda qoldiradi
        for (MedicalService s : serviceRepository.findByCatalogId(id)) {
            s.setName(name);
            s.setDurationMinutes(req.durationMinutes());
            if (req.applyPrice()) s.setPrice(c.getPrice());
        }
        serviceRepository.flush();
        auditService.log(AuditAction.SERVICE_CATALOG_SAVED, "service_catalog", id,
                name + (req.applyPrice() ? ", narx hammaga: " + c.getPrice() : ""));
        return get(id);
    }

    /** To'liq ro'yxat: yangilari ulanadi (yoki yashirilgani qayta ko'rsatiladi), ro'yxatda yo'qlari yashiriladi. */
    @Transactional
    public CatalogDtos.Entry setDoctors(Long id, List<Long> doctorIds) {
        ServiceCatalog c = load(id);
        Set<Long> wanted = new HashSet<>(doctorIds);
        Set<Long> linked = new HashSet<>();
        for (MedicalService s : serviceRepository.findByCatalogId(id)) {
            Long doctorId = s.getDoctor().getId();
            linked.add(doctorId);
            s.setActive(wanted.contains(doctorId) && c.isActive());
        }
        for (Long doctorId : wanted) {
            if (!linked.contains(doctorId)) attach(c, doctor(doctorId));
        }
        serviceRepository.flush();
        auditService.log(AuditAction.SERVICE_CATALOG_SAVED, "service_catalog", id,
                c.getName() + ": " + wanted.size() + " ta shifokor");
        return get(id);
    }

    /** Shifokor sahifasidan "Katalogdan qo'shish". */
    @Transactional
    public ServiceResponse attachDoctor(Long id, Long doctorId) {
        ServiceCatalog c = load(id);
        if (!c.isActive()) throw new BadRequestException("Xizmat yashirilgan: avval katalogda ko'rsating");
        Doctor doctor = doctor(doctorId);
        MedicalService existing = serviceRepository.findByCatalogId(id).stream()
                .filter(s -> s.getDoctor().getId().equals(doctorId))
                .min(Comparator.comparing(MedicalService::getId)).orElse(null);
        if (existing != null) {
            if (existing.isActive()) throw new ConflictException("Bu shifokorda bu xizmat allaqachon bor");
            existing.setActive(true);
            return ServiceResponse.from(existing);
        }
        MedicalService s = attach(c, doctor);
        serviceRepository.flush();
        return ServiceResponse.from(s);
    }

    /** Yashirish: hamma shifokorlarda; ko'rsatish: katalog va unga ulangan hamma shifokorlarda. */
    @Transactional
    public CatalogDtos.Entry setActive(Long id, boolean active) {
        ServiceCatalog c = load(id);
        c.setActive(active);
        serviceRepository.findByCatalogId(id).forEach(s -> s.setActive(active));
        return get(id);
    }

    /** Faqat hech bir shifokorga ulanmagan (masalan, xato yozilgan) xizmatni o'chirish mumkin. */
    @Transactional
    public void delete(Long id) {
        ServiceCatalog c = load(id);
        if (serviceRepository.countByCatalogId(id) > 0) {
            throw new BadRequestException("Xizmat shifokorlarga ulangan: o'chirib bo'lmaydi, yashiring");
        }
        catalogRepository.delete(c);
    }

    private MedicalService attach(ServiceCatalog c, Doctor doctor) {
        if (!doctor.isActive()) throw new BadRequestException("Shifokor faol emas: " + doctor.getUser().getFullName());
        MedicalService s = serviceRepository.save(new MedicalService(doctor, c.getName(), c.getDurationMinutes(), c.getPrice()));
        s.setCatalogId(c.getId()); // bazada trigger qo'yadi; javob uchun xotiradagi nusxada ham bo'lsin
        return s;
    }

    private CatalogDtos.Entry get(Long id) {
        ServiceCatalog c = load(id);
        return toEntry(c, serviceRepository.findByCatalogId(id));
    }

    private static CatalogDtos.Entry toEntry(ServiceCatalog c, List<MedicalService> services) {
        List<CatalogDtos.DoctorLink> doctors = services.stream()
                .sorted(Comparator.comparing((MedicalService s) -> !s.isActive())
                        .thenComparing(s -> s.getDoctor().getUser().getFullName()))
                .map(s -> new CatalogDtos.DoctorLink(s.getId(), s.getDoctor().getId(), s.getDoctor().getUser().getFullName(),
                        s.getDoctor().getSpecialty().getName(), s.getPrice(), s.getDurationMinutes(), s.isActive()))
                .toList();
        return new CatalogDtos.Entry(c.getId(), c.getName(), c.getDurationMinutes(), c.getPrice(), c.isActive(), doctors);
    }

    private ServiceCatalog load(Long id) {
        return catalogRepository.findById(id).orElseThrow(() -> new NotFoundException("Xizmat topilmadi"));
    }

    private Doctor doctor(Long id) {
        return doctorRepository.findById(id).orElseThrow(() -> new NotFoundException("Shifokor topilmadi"));
    }

    private static BigDecimal money(BigDecimal value) {
        return value.setScale(2, RoundingMode.HALF_UP);
    }
}
