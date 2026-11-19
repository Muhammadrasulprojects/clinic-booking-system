package uz.klinika.template;

import uz.klinika.record.RecordRequest;

import java.util.List;

public record TemplateResponse(Long id, String name, String complaints, String diagnosis, String icd10Code,
                               String recommendations, List<uz.klinika.record.RecordRequest.Item> items) {
}
