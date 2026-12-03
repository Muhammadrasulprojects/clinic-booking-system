package uz.klinika.record;

import uz.klinika.appointment.Appointment;
import uz.klinika.common.I18n;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public record RecordResponse(
        Long id,                 // null: yozuv hali yaratilmagan (shifokor uchun bo'sh shakl)
        Long appointmentId,
        LocalDateTime visitAt,
        Long patientId,          // akkaunt egasi
        Long familyMemberId,     // null: egasining o'zi
        String patientName,      // qabulga kelgan kishi
        String doctorName,
        String specialtyName,
        String serviceName,
        String complaints,
        String diagnosis,
        String icd10Code,
        String recommendations,
        List<Item> items,
        LocalDateTime createdAt,
        LocalDateTime updatedAt,
        LocalDateTime freeEditUntil,   // shu vaqtgacha erkin tahrirlanadi
        boolean locked,                // true: faqat sababi ko'rsatilgan tuzatish mumkin
        List<Amendment> amendments     // tuzatishlar: kim, qachon, nima uchun
) {
    public record Item(String drugName, String dosage, String frequency, String duration, String note,
                       Integer timesPerDay, Integer days, Long stockItemId, BigDecimal quantity) {
        public Item(String drugName, String dosage, String frequency, String duration, String note,
                    Integer timesPerDay, Integer days) {
            this(drugName, dosage, frequency, duration, note, timesPerDay, days, null, null);
        }

        public Item(String drugName, String dosage, String frequency, String duration, String note) {
            this(drugName, dosage, frequency, duration, note, null, null, null, null);
        }

        /** Qanday ichish: shifokor matn yozgan bo'lsa o'sha, bo'lmasa "kuniga N mahal" (tanlangan tilda). */
        public String howOften(String lang) {
            if (frequency != null && !frequency.isBlank()) return frequency;
            if (timesPerDay == null) return null;
            return I18n.pick(lang, "Kuniga " + timesPerDay + " mahal", timesPerDay + " раз(а) в день",
                    timesPerDay + (timesPerDay == 1 ? " time a day" : " times a day"));
        }

        /** Necha kun: shifokor matn yozgan bo'lsa o'sha, bo'lmasa "N kun". */
        public String howLong(String lang) {
            if (duration != null && !duration.isBlank()) return duration;
            if (days == null) return null;
            return I18n.pick(lang, days + " kun", days + " дн.", days + (days == 1 ? " day" : " days"));
        }
    }

    public record Amendment(String editedByName, String reason, LocalDateTime createdAt) {
    }

    public static RecordResponse from(MedicalRecord r, LocalDateTime now, int freeEditHours) {
        Appointment a = r.getAppointment();
        LocalDateTime until = r.getCreatedAt() == null ? null : r.getCreatedAt().plusHours(freeEditHours);
        return new RecordResponse(
                r.getId(), a.getId(), a.getStartAt(),
                r.getPatient().getId(), a.getFamilyMemberId(), a.getPersonName(),
                r.getDoctor().getUser().getFullName(), r.getDoctor().getSpecialty().getName(),
                a.getServiceName(),
                r.getComplaints(), r.getDiagnosis(), r.getIcd10Code(), r.getRecommendations(),
                r.getItems().stream()
                        .map(i -> new Item(i.getDrugName(), i.getDosage(), i.getFrequency(), i.getDuration(), i.getNote(),
                                i.getTimesPerDay(), i.getDays(), i.getStockItemId(), i.getQuantity()))
                        .toList(),
                r.getCreatedAt(), r.getUpdatedAt(),
                until, until != null && now.isAfter(until),
                r.getRevisions().stream()
                        .map(v -> new Amendment(v.getEditedByName(), v.getReason(), v.getCreatedAt()))
                        .toList());
    }

    /** Yozuv hali yo'q: shifokor to'ldirishi uchun bemor va tashrif ma'lumotlari bilan bo'sh shakl. */
    public static RecordResponse draft(Appointment a) {
        return new RecordResponse(
                null, a.getId(), a.getStartAt(),
                a.getPatient().getId(), a.getFamilyMemberId(), a.getPersonName(),
                a.getDoctor().getUser().getFullName(), a.getDoctor().getSpecialty().getName(),
                a.getServiceName(),
                null, null, null, null, List.of(), null, null, null, false, List.of());
    }
}
