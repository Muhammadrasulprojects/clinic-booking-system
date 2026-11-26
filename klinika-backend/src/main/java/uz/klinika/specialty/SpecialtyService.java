package uz.klinika.specialty;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import uz.klinika.cache.DoctorListCache;
import uz.klinika.common.ConflictException;
import uz.klinika.common.NotFoundException;
import uz.klinika.doctor.DoctorRepository;

import java.util.List;

@Service
@RequiredArgsConstructor
public class SpecialtyService {

    private final SpecialtyRepository specialtyRepository;
    private final DoctorRepository doctorRepository;
    private final DoctorListCache doctorListCache;

    @Transactional(readOnly = true)
    public List<SpecialtyResponse> findAll() {
        return doctorListCache.specialties(
                () -> specialtyRepository.findAllByOrderByNameAsc().stream().map(SpecialtyResponse::from).toList());
    }

    @Transactional
    public SpecialtyResponse create(SpecialtyRequest req) {
        String name = req.name().trim();
        if (specialtyRepository.existsByNameIgnoreCase(name)) {
            throw new ConflictException("Bunday mutaxassislik allaqachon bor");
        }
        Specialty created = new Specialty(name);
        return SpecialtyResponse.from(specialtyRepository.save(created));
    }

    @Transactional
    public SpecialtyResponse update(Long id, SpecialtyRequest req) {
        Specialty specialty = get(id);
        String name = req.name().trim();
        specialtyRepository.findByNameIgnoreCase(name)
                .filter(other -> !other.getId().equals(id))
                .ifPresent(other -> {
                    throw new ConflictException("Bunday mutaxassislik allaqachon bor");
                });
        specialty.setName(name);
        doctorListCache.evict(); // shifokorlar ro'yxatida shu nom ko'rinadi
        return SpecialtyResponse.from(specialty);
    }

    @Transactional
    public void delete(Long id) {
        Specialty specialty = get(id);
        if (doctorRepository.existsBySpecialtyId(id)) {
            throw new ConflictException("Bu mutaxassislikka biriktirilgan shifokorlar bor, avval ularni o'zgartiring");
        }
        specialtyRepository.delete(specialty);
    }

    public Specialty get(Long id) {
        return specialtyRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Mutaxassislik topilmadi"));
    }
}
