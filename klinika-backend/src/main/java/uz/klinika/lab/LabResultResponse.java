package uz.klinika.lab;

import java.time.LocalDateTime;

public record LabResultResponse(
        Long id,
        String title,
        String fileName,
        String contentType,
        long sizeBytes,
        Long familyMemberId,
        String patientName,       // kimning tahlili (oila a'zosi yoki akkaunt egasi)
        Long uploadedBy,
        String uploadedByName,
        LocalDateTime createdAt
) {
    public static LabResultResponse from(LabResult l) {
        return new LabResultResponse(l.getId(), l.getTitle(), l.getFileName(), l.getContentType(), l.getSizeBytes(),
                l.getFamilyMemberId(), l.getPersonName(), l.getUploadedBy(), l.getUploadedByName(), l.getCreatedAt());
    }
}
