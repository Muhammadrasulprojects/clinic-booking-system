package uz.klinika.template;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import uz.klinika.common.ConflictException;
import uz.klinika.common.NotFoundException;
import uz.klinika.doctor.DoctorRepository;
import uz.klinika.record.RecordRequest;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;

/** Shifokorning shaxsiy shablonlari. Boshqa shifokor ularni ko'rmaydi va o'zgartira olmaydi. */
@Service
@RequiredArgsConstructor
public class TemplateService {

    private static final int MAX_TEMPLATES = 100;

    private final RecordTemplateRepository repository;
    private final DoctorRepository doctorRepository;
    private final ObjectMapper objectMapper;
    private final Clock clock;

    @Transactional(readOnly = true)
    public List<TemplateResponse> list(Long doctorUserId) {
        return repository.findForDoctor(doctorId(doctorUserId)).stream().map(this::toResponse).toList();
    }

    @Transactional
    public TemplateResponse create(Long doctorUserId, TemplateRequest req) {
        Long doctorId = doctorId(doctorUserId);
        if (repository.findForDoctor(doctorId).size() >= MAX_TEMPLATES) {
            throw new ConflictException("Shablonlar soni " + MAX_TEMPLATES + " tadan oshmasin");
        }
        assertNameFree(doctorId, req.name(), null);
        RecordTemplate t = new RecordTemplate();
        t.setDoctorId(doctorId);
        t.setCreatedAt(LocalDateTime.now(clock));
        return toResponse(repository.save(fill(t, req)));
    }

    @Transactional
    public TemplateResponse update(Long doctorUserId, Long id, TemplateRequest req) {
        Long doctorId = doctorId(doctorUserId);
        RecordTemplate t = own(doctorId, id);
        assertNameFree(doctorId, req.name(), id);
        return toResponse(fill(t, req));
    }

    @Transactional
    public void delete(Long doctorUserId, Long id) {
        repository.delete(own(doctorId(doctorUserId), id));
    }

    private RecordTemplate fill(RecordTemplate t, TemplateRequest req) {
        t.setName(req.name().trim());
        t.setComplaints(blank(req.complaints()));
        t.setDiagnosis(blank(req.diagnosis()));
        t.setIcd10Code(blank(req.icd10Code()));
        t.setRecommendations(blank(req.recommendations()));
        try {
            t.setItemsJson(objectMapper.writeValueAsString(req.items()));
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Shablonni saqlab bo'lmadi", e);
        }
        t.setUpdatedAt(LocalDateTime.now(clock));
        return t;
    }

    private TemplateResponse toResponse(RecordTemplate t) {
        List<RecordRequest.Item> items;
        try {
            items = objectMapper.readValue(t.getItemsJson(), new TypeReference<>() {
            });
        } catch (JsonProcessingException e) {
            items = List.of();
        }
        return new TemplateResponse(t.getId(), t.getName(), t.getComplaints(), t.getDiagnosis(), t.getIcd10Code(),
                t.getRecommendations(), items);
    }

    private RecordTemplate own(Long doctorId, Long id) {
        return repository.findById(id).filter(t -> t.getDoctorId().equals(doctorId))
                .orElseThrow(() -> new NotFoundException("Shablon topilmadi"));
    }

    private void assertNameFree(Long doctorId, String name, Long selfId) {
        repository.findByDoctorAndName(doctorId, name.trim()).ifPresent(other -> {
            if (!other.getId().equals(selfId)) {
                throw new ConflictException("Bunday nomli shablon allaqachon bor");
            }
        });
    }

    private Long doctorId(Long userId) {
        return doctorRepository.findByUserId(userId).orElseThrow(() -> new NotFoundException("Shifokor profili topilmadi")).getId();
    }

    private static String blank(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }
}
