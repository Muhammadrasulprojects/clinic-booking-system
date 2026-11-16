package uz.klinika.appointment;

import jakarta.validation.constraints.Size;

/** Bo'sh yoki null yuborilsa, izoh o'chiriladi. */
public record DoctorNoteRequest(
        @Size(max = 2000, message = "Izoh 2000 belgidan oshmasin") String note
) {
}
