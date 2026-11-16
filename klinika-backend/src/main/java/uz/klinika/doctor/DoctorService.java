package uz.klinika.doctor;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import uz.klinika.appointment.AppointmentRepository;
import uz.klinika.auth.AuthService;
import uz.klinika.catalog.MedicalService;
import uz.klinika.catalog.MedicalServiceRepository;
import uz.klinika.common.ConflictException;
import uz.klinika.common.NotFoundException;
import uz.klinika.common.PageRequests;
import uz.klinika.common.PageResponse;
import uz.klinika.review.RatingSummary;
import uz.klinika.review.ReviewService;
import uz.klinika.schedule.ScheduleService;
import uz.klinika.specialty.SpecialtyService;
import uz.klinika.timeoff.TimeOffService;
import uz.klinika.user.Role;
import uz.klinika.user.User;
import uz.klinika.user.UserRepository;

import java.time.Clock;
import java.time.LocalDateTime;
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
    private final MedicalServiceRepository medicalServiceRepository;
    private final AppointmentRepository appointmentRepository;
    private final PasswordEncoder passwordEncoder;
    private final Clock clock;

    /** Ochiq ro'yxat: faqat faol shifokorlar. Admin uchun onlyActive=false. */
    @Transactional(readOnly = true)
    public PageResponse<DoctorResponse> search(Long specialtyId, String q, boolean onlyActive, int page, int size) {
        Specification<Doctor> spec = Specification.allOf(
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
        Doctor doctor = getActive(id);
        return DoctorResponse.from(doctor,
                        scheduleService.getForDoctor(doctor.getId()),
                        timeOffService.upcomingPublic(doctor.getId()))
                .withRating(reviewService.summaries(java.util.List.of(doctor.getId())).get(doctor.getId()));
    }

    @Transactional
    public DoctorResponse create(CreateDoctorRequest req) {
        String email = AuthService.normalize(req.email());
        if (userRepository.existsByEmail(email)) {
            throw new ConflictException("Bu email bilan foydalanuvchi allaqachon mavjud");
        }
        User user = userRepository.save(new User(
                email, passwordEncoder.encode(req.password()), req.fullName().trim(), req.phone(), Role.DOCTOR));

        Doctor doctor = new Doctor();
        doctor.setUser(user);
        doctor.setSpecialty(specialtyService.get(req.specialtyId()));
        doctor.setBio(req.bio());
        doctor.setExperienceYears(req.experienceYears());
        doctor.setPhotoUrl(req.photoUrl());
        doctor.setSlotMinutes(req.slotMinutes());
        doctor.setRoom(blankToNull(req.room()));
        doctorRepository.save(doctor);
        medicalServiceRepository.save(
                new MedicalService(doctor, "Konsultatsiya", req.slotMinutes(), req.consultationPrice()));
        return DoctorResponse.from(doctor);
    }

    @Transactional
    public DoctorResponse update(Long id, UpdateDoctorRequest req) {
        Doctor doctor = getAny(id);
        doctor.getUser().setFullName(req.fullName().trim());
        doctor.getUser().setPhone(req.phone());
        doctor.setSpecialty(specialtyService.get(req.specialtyId()));
        doctor.setBio(req.bio());
        doctor.setExperienceYears(req.experienceYears());
        doctor.setPhotoUrl(req.photoUrl());
        doctor.setSlotMinutes(req.slotMinutes());
        doctor.setRoom(blankToNull(req.room()));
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
        appointmentRepository.cancelFutureForDoctor(doctor.getId(), LocalDateTime.now(clock));
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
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
