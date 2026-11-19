package uz.klinika.orders;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** LAB: title = tahlillar ro'yxati. REFERRAL: title = yo'llanma sababi, targetSpecialtyId majburiy. */
public record OrderRequest(
        @NotNull OrderKind kind,
        @NotBlank @Size(max = 200) String title,
        @Size(max = 1000) String note,
        Long targetSpecialtyId
) {
}
