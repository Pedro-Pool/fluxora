package com.fluxora.validation.recurrence;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

import java.time.LocalDate;

public class RecurrenceStartDateValidator implements ConstraintValidator<ValidRecurrenceStartDate, LocalDate> {

    @Override
    public boolean isValid(LocalDate startDate, ConstraintValidatorContext context) {
        if (startDate == null) {
            return true;
        }

        return !startDate.isBefore(LocalDate.now());
    }
}
