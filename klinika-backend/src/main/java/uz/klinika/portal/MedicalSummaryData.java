package uz.klinika.portal;

import uz.klinika.certificate.CertificateDtos;
import uz.klinika.health.HealthDtos;
import uz.klinika.lab.LabResultResponse;
import uz.klinika.labvalue.LabValueDtos;
import uz.klinika.medication.MedicationResponse;
import uz.klinika.record.RecordResponse;

import java.time.LocalDate;
import java.util.List;

/** Ko'chirmaga kiradigan hamma narsa: davr va shaxs bo'yicha allaqachon saralangan. */
record MedicalSummaryData(String personName, HealthDtos.Response health, List<RecordResponse> records,
                          List<LabValueDtos.Response> values, List<MedicationResponse> medications,
                          List<CertificateDtos.Response> certificates, List<LabResultResponse> files,
                          LocalDate from, LocalDate to, boolean attachments) {
}
