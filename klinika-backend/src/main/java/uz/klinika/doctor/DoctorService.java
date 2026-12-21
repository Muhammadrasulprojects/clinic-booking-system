package uz.klinika.doctor;

import uz.klinika.common.Phones;
import uz.klinika.common.World;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import uz.klinika.appointment.AppointmentRepository;
import uz.klinika.audit.AuditAction;
import uz.klinika.audit.AuditService;
import uz.klinika.auth.AuthService;
import uz.klinika.cache.DoctorListCache;
import uz.klinika.catalog.MedicalService;
import uz.klinika.catalog.MedicalServiceRepository;
import uz.klinika.common.ConflictException;
import uz.klinika.common.NotFoundException;
import uz.klinika.common.PageRequests;
import uz.klinika.common.PageResponse;
import uz.klinika.review.RatingSummary;
import uz.klinika.review.ReviewService;
import uz.klinika.room.RoomService;
import uz.klinika.schedule.ScheduleService;
import uz.klinika.security.PasswordPolicy;
import uz.klinika.specialty.SpecialtyService;
import uz.klinika.timeoff.TimeOffService;
import uz.klinika.user.Role;
import uz.klinika.user.User;
import uz.klinika.user.UserRepository;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class DoctorService {

    private final DoctorRepository doctorRepository;
    private final UserRepository userRepository;
    private final SpecialtyService specialtyService;
    private final ScheduleService scheduleService;
    private final TimeOffService timeOffService;
    private final ReviewService reviewService;
    private final RoomService roomService;
    private final DoctorPhotoService photoService;
    private final MedicalServiceRepository medicalServiceRepository;
    private final AppointmentRepository appointmentRepository;
    private final PasswordEncoder passwordEncoder;
    private final DoctorListCache doctorListCache;
    private final World world;
    private final AuditService auditService;
    private final Clock clock;

    /** Ochiq ro'yxat: faqat faol shifokorlar. Admin uchun onlyActive=false. */
    @Transactional(readOnly = true)
    public PageResponse<DoctorResponse> search(Long specialtyId, String q, boolean onlyActive, int page, int size) {
        // Faqat ochiq ro'yxat keshlanadi va faqat qidiruv matnisiz: har bir qidiruv so'zini keshlash
        // xotirani to'ldiradi, foydasi esa kam. Admin doim yangi ma'lumotni ko'rishi kerak.
        // Ochiq ro'yxatda faqat shu dunyo shifokorlari: haqiqiy saytda demo shifokor yo'q, demo bemor esa faqat uni ko'radi
        Boolean demo = onlyActive ? world.demo() : null;
        if (onlyActive && (q == null || q.isBlank())) {
            return doctorListCache.get(demo, specialtyId, page, size, () -> load(demo, specialtyId, null, true, page, size));
        }
        return load(demo, specialtyId, q, onlyActive, page, size);
    }

    private PageResponse<DoctorResponse> load(Boolean demo, Long specialtyId, String q, boolean onlyActive, int page, int size) {
        Specification<Doctor> spec = Specification.allOf(
                DoctorSpecs.inWorld(demo),
                DoctorSpecs.activeOnly(onlyActive),
                DoctorSpecs.hasSpecialty(specialtyId),
                DoctorSpecs.nameContains(q));
        var pageable = PageRequests.of(page, size, Sort.by("user.fullName"));
        var doctors = doctorRepository.findAll(spec, pageable);
        // Sahifadagi barcha shifokorlar reytingi bitta so'rovda (N+1 emas)
        Map<Long, RatingSummary> ratings = reviewService.summaries(
                doctors.getContent().stream().map(Doctor::getId).toList());
        return PageResponse.from(doctors.map(d -> DoctorResponse.from(d).withRating(ratings.get(d.getId()))));
    }

    /** Shifokor profili: ish kunlari bilan birga. */
    @Transactional(readOnly = true)
    public DoctorResponse getPublicProfile(Long id) {
        world.check(getActive(id).getUser());
        // Keshlanadi (Redis, versiya bilan): shifokor, jadval, dam olish yoki baho o'zgarsa, kesh o'zi yangilanadi
        return doctorListCache.profile(id, () -> {
            Doctor doctor = getActive(id);
            return DoctorResponse.from(doctor,
                            scheduleService.getForDoctor(doctor.getId()),
                            timeOffService.upcomingPublic(doctor.getId()))
                    .withRating(reviewService.summaries(List.of(doctor.getId())).get(doctor.getId()));
        });
    }

    @Transactional
    public DoctorResponse create(CreateDoctorRequest req) {
        String email = AuthService.normalize(req.email());
        if (userRepository.existsByEmail(email)) {
            throw new ConflictException("Bu email bilan foydalanuvchi allaqachon mavjud");
        }
        PasswordPolicy.check(req.password(), email, req.fullName());
        User user = userRepository.save(new User(
                email, passwordEncoder.encode(req.password()), req.fullName().trim(), Phones.normalize(req.phone(), "phone", false), Role.DOCTOR));

        Doctor doctor = new Doctor();
        doctor.setUser(user);
        doctor.setSpecialty(specialtyService.get(req.specialtyId()));
        doctor.setBio(req.bio());
        doctor.setExperienceYears(req.experienceYears());
        doctor.setPhotoUrl(req.photoUrl());
        doctor.setSlotMinutes(req.slotMinutes());
        doctor.setRoom(req.roomId() == null ? null : roomService.get(req.roomId()));
        doctorRepository.save(doctor);
        medicalServiceRepository.save(
                new MedicalService(doctor, "Konsultatsiya", req.slotMinutes(), req.consultationPrice()));
        doctorListCache.evict();
        auditService.log(AuditAction.DOCTOR_CREATED, "doctor", doctor.getId(), user.getFullName());
        return DoctorResponse.from(doctor);
    }

    @Transactional
    public DoctorResponse update(Long id, UpdateDoctorRequest req) {
        Doctor doctor = getAny(id);
        doctor.getUser().setFullName(req.fullName().trim());
        doctor.getUser().setPhone(Phones.normalize(req.phone(), "phone", false));
        doctor.setSpecialty(specialtyService.get(req.specialtyId()));
        doctor.setBio(req.bio());
        doctor.setExperienceYears(req.experienceYears());
        photoService.applyUrl(doctor, req.photoUrl()); // yuklangan rasm boshqa manzilga almashsa, eski fayl o'chadi
        doctor.setSlotMinutes(req.slotMinutes());
        doctor.setRoom(req.roomId() == null ? null : roomService.get(req.roomId()));
        doctorListCache.evict();
        auditService.log(AuditAction.DOCTOR_UPDATED, "doctor", doctor.getId(), doctor.getUser().getFullName());
        return DoctorResponse.from(doctor);
    }

    /**
     * "O'chirish" aslida faolsizlantirish: o'tgan qabullar tarixi saqlanib qolishi kerak.
     * Shifokor tizimga kira olmaydi, kelgusi qabullari bekor qilinadi.
     */
    @Transactional
    public void deactivate(Long id) {
        Doctor doctor = getAny(id);
        doctor.setActive(false);
        doctor.getUser().setEnabled(false);
        String name = doctor.getUser().getFullName();
        Long doctorId = doctor.getId();
        // Quyidagi so'rov persistence context'ni tozalaydi, shuning uchun kerakli qiymatlar oldin olinadi
        appointmentRepository.cancelFutureForDoctor(doctorId, LocalDateTime.now(clock));
        doctorListCache.evict();
        auditService.log(AuditAction.DOCTOR_DEACTIVATED, "doctor", doctorId, name);
    }

    public Doctor getActive(Long id) {
        return doctorRepository.findWithDetailsById(id)
                .filter(Doctor::isActive)
                .orElseThrow(() -> new NotFoundException("Shifokor topilmadi"));
    }

    public Doctor getAny(Long id) {
        return doctorRepository.findWithDetailsById(id)
                .orElseThrow(() -> new NotFoundException("Shifokor topilmadi"));
    }

    public Doctor getByUserId(Long userId) {
        return doctorRepository.findByUserId(userId)
                .orElseThrow(() -> new NotFoundException("Shifokor profili topilmadi"));
    }
}
