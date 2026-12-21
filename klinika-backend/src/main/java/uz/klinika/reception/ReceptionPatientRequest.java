package uz.klinika.reception;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import uz.klinika.common.PersonName;
import uz.klinika.common.UzPhone;

/** Klinikaga kelgan yoki qo'ng'iroq qilgan yangi bemor. Email ixtiyoriy: ko'p bemorlarda u yo'q. */
public record ReceptionPatientRequest(
        @NotBlank(message = "Ism kiritilmagan") @Size(max = 150) @PersonName String fullName,
        @NotBlank(message = "Telefon kiritilmagan") @UzPhone String phone,
        @Email(message = "Email noto'g'ri") String email
) {
}
