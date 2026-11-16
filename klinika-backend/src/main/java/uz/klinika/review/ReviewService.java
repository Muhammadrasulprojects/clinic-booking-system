package uz.klinika.review;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import uz.klinika.appointment.Appointment;
import uz.klinika.appointment.AppointmentRepository;
import uz.klinika.appointment.AppointmentStatus;
import uz.klinika.common.BadRequestException;
import uz.klinika.common.ConflictException;
import uz.klinika.common.NotFoundException;
import uz.klinika.common.PageRequests;
import uz.klinika.common.PageResponse;

import java.util.Collection;
import java.util.HashMap;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class ReviewService {

    private final ReviewRepository reviewRepository;
    private final AppointmentRepository appointmentRepository;

    /** Baho faqat o'z, o'tkazilgan qabuliga va faqat bir marta qo'yiladi. */
    @Transactional
    public ReviewResponse create(Long patientId, Long appointmentId, ReviewRequest req) {
        Appointment a = appointmentRepository.findWithDetailsById(appointmentId)
                .filter(x -> x.getPatient().getId().equals(patientId))
                .orElseThrow(() -> new NotFoundException("Qabul topilmadi"));
        if (a.getStatus() != AppointmentStatus.COMPLETED) {
            throw new BadRequestException("Baho faqat o'tkazilgan qabulga qo'yiladi");
        }
        if (reviewRepository.existsByAppointmentId(appointmentId)) {
            throw new ConflictException("Bu qabulga allaqachon baho qo'ygansiz");
        }
        String comment = req.comment() == null || req.comment().isBlank() ? null : req.comment().trim();
        return ReviewResponse.from(reviewRepository.save(new Review(a, req.rating(), comment)));
    }

    @Transactional(readOnly = true)
    public PageResponse<ReviewResponse> forDoctor(Long doctorId, int page, int size) {
        var pageable = PageRequests.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt"));
        return PageResponse.from(reviewRepository.findByDoctorId(doctorId, pageable).map(ReviewResponse::from));
    }

    @Transactional(readOnly = true)
    public Map<Long, RatingSummary> summaries(Collection<Long> doctorIds) {
        Map<Long, RatingSummary> result = new HashMap<>();
        if (doctorIds.isEmpty()) return result;
        for (Object[] row : reviewRepository.summaries(doctorIds)) {
            double avg = Math.round(((Number) row[1]).doubleValue() * 10) / 10.0;
            result.put((Long) row[0], new RatingSummary(avg, ((Number) row[2]).longValue()));
        }
        return result;
    }

    @Transactional(readOnly = true)
    public Map<Long, Integer> ratingsForAppointments(Collection<Long> appointmentIds) {
        Map<Long, Integer> result = new HashMap<>();
        if (appointmentIds.isEmpty()) return result;
        for (Object[] row : reviewRepository.ratingsFor(appointmentIds)) {
            result.put((Long) row[0], ((Number) row[1]).intValue());
        }
        return result;
    }
}
