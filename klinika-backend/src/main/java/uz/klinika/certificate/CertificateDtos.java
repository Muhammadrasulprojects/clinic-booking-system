package uz.klinika.certificate;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.time.LocalDateTime;

public final class CertificateDtos {

    private CertificateDtos() {
    }

    /**
     * VISIT: qabulda bo'lgani haqida. SICK_LEAVE: validFrom/validTo majburiy (ish/o'qishdan ozod).
     * HEALTHY: ko'rikda o'tkir kasallik belgisi yo'q (note: maqsad, masalan "basseyn uchun").
     * CUSTOM: title va note (matn) majburiy. includeDiagnosis: tashxis hujjatga yoziladi (sukut bo'yicha yozilmaydi).
     */
    public record IssueRequest(
            @NotNull CertificateType type,
            @Size(max = 150) String title,
            @Size(max = 1500) String note,
            LocalDate validFrom,
            LocalDate validTo,
            boolean includeDiagnosis,
            @Pattern(regexp = "uz|ru|en", message = "Til faqat uz, ru yoki en") String lang
    ) {
    }

    public record RevokeRequest(@Size(max = 200) String reason) {
    }

    public record Response(Long id, String number, String token, Long appointmentId, CertificateType type, String title,
                           String body, String personName, String doctorName, LocalDate validFrom, LocalDate validTo,
                           LocalDateTime issuedAt, boolean revoked, String revokedReason, String specialty,
                           LocalDateTime revokedAt) {
        static Response from(Certificate c) {
            return new Response(c.getId(), c.getNumber(), c.getToken(), c.getAppointmentId(), c.getType(), c.getTitle(),
                    c.getBody(), c.getPersonName(), c.getDoctorName(), c.getValidFrom(), c.getValidTo(), c.getIssuedAt(),
                    c.getRevokedAt() != null, c.getRevokedReason(), c.getSpecialty(), c.getRevokedAt());
        }
    }

    /** Ommaviy tekshiruv javobi: shaxsiy ma'lumotlar yashiriladi (ism qisqartiriladi, tashxis ko'rsatilmaydi). */
    public record Verification(boolean found, boolean valid, String number, String title, String personMasked,
                               String doctorName, LocalDate validFrom, LocalDate validTo, LocalDateTime issuedAt,
                               boolean revoked, CertificateType type, String specialty, LocalDateTime revokedAt,
                               String state) {
        static Verification notFound() {
            return new Verification(false, false, null, null, null, null, null, null, null, false, null, null, null, "NOT_FOUND");
        }
    }

    /** Admin ro'yxati uchun: ma'lumotnoma va bemor akkaunti. */
    public record AdminRow(Long id, String number, String token, Long appointmentId, Long patientId, CertificateType type,
                           String title, String body, String personName, String doctorName, String specialty,
                           LocalDate validFrom, LocalDate validTo, LocalDateTime issuedAt, boolean revoked,
                           LocalDateTime revokedAt, String revokedReason) {
        static AdminRow from(Certificate c) {
            return new AdminRow(c.getId(), c.getNumber(), c.getToken(), c.getAppointmentId(), c.getPatientId(), c.getType(),
                    c.getTitle(), c.getBody(), c.getPersonName(), c.getDoctorName(), c.getSpecialty(), c.getValidFrom(),
                    c.getValidTo(), c.getIssuedAt(), c.getRevokedAt() != null, c.getRevokedAt(), c.getRevokedReason());
        }
    }
}
