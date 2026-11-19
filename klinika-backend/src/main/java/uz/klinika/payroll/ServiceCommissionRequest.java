package uz.klinika.payroll;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;

import java.math.BigDecimal;

/** percent == null: xizmat uchun alohida foiz yo'q, shifokorning umumiy foizi qo'llanadi. */
public record ServiceCommissionRequest(@DecimalMin("0") @DecimalMax("100") BigDecimal percent) {
}
