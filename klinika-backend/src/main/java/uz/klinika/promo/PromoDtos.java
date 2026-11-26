package uz.klinika.promo;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public final class PromoDtos {

    private PromoDtos() {
    }

    public record SaveRequest(
            @NotBlank(message = "Kodni kiriting") @Pattern(regexp = "^[A-Za-z0-9_-]{3,30}$", message = "Kod: 3-30 ta lotin harf, raqam, - yoki _") String code,
            @Size(max = 200) String description,
            @NotNull @Pattern(regexp = "PERCENT|FIXED", message = "Turi PERCENT yoki FIXED") String kind,
            @NotNull @DecimalMin(value = "0.01", message = "Qiymat 0 dan katta bo'lsin") BigDecimal value,
            @DecimalMin("0") BigDecimal minAmount,
            @DecimalMin("0.01") BigDecimal maxDiscount,
            LocalDate validFrom,
            LocalDate validTo,
            @Min(1) @Max(1000000) Integer maxUses,
            boolean oncePerPatient,
            boolean active
    ) {
    }

    public record Promo(Long id, String code, String description, String kind, BigDecimal value, BigDecimal minAmount,
                        BigDecimal maxDiscount, LocalDate validFrom, LocalDate validTo, Integer maxUses, int usedCount,
                        boolean oncePerPatient, String ownerName, String source, boolean active) {
    }

    public record ApplyRequest(@NotBlank(message = "Promo-kodni kiriting") @Size(max = 30) String code) {
    }

    /** Bemorning shaxsiy kuponi (do'st chaqirish mukofoti). */
    public record Coupon(String code, String kind, BigDecimal value, BigDecimal maxDiscount, LocalDate validTo, String source) {
    }

    public record Invite(String code, int invited, int rewarded, int percent, List<Coupon> coupons) {
    }
}
