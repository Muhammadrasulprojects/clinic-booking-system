package uz.klinika.reception;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Klinikaga kelgan yoki qo'ng'iroq qilgan yangi bemor. Email ixtiyoriy: ko'p bemorlarda u yo'q. */
public record ReceptionPatientRequest(
        @NotBlank(message = "Ism kiritilmagan") @Size(max = 150) String fullName,
        @NotBlank(message = "Telefon kiritilmagan")
        @Pattern(regexp = "^\\+?[0-9 ()-]{7,20}$", message = "Telefon raqam noto'g'ri") String phone,
        @Email(message = "Email noto'g'ri") String email
) {
}
