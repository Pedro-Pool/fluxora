package com.fluxora.validation.recurrence;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

@Target(
        {ElementType.FIELD,
        ElementType.PARAMETER,
        ElementType.RECORD_COMPONENT}
)
@Retention(RetentionPolicy.RUNTIME)
@Constraint(validatedBy = RecurrenceStartDateValidator.class)
public @interface ValidRecurrenceStartDate {

    String message() default "Recurrence start date cannot be in the past";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}
