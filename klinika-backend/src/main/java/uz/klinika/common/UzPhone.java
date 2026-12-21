package uz.klinika.common;

import jakarta.validation.Constraint;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import jakarta.validation.Payload;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * DTO maydoni: O'zbekiston telefon raqami ({@link Phones} qoidalari). Bo'sh qiymat bu yerda o'tadi \u2014
 * majburiy maydonga qo'shimcha {@code @NotBlank} qo'yiladi.
 */
@Target({ElementType.FIELD, ElementType.PARAMETER, ElementType.RECORD_COMPONENT})
@Retention(RetentionPolicy.RUNTIME)
@Constraint(validatedBy = UzPhone.Validator.class)
public @interface UzPhone {

    String message() default Phones.INVALID;

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};

    class Validator implements ConstraintValidator<UzPhone, String> {
        @Override
        public boolean isValid(String value, ConstraintValidatorContext context) {
            return value == null || value.isBlank() || Phones.valid(value);
        }
    }
}
