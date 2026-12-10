package com.fluxora.validation.recurrence;

import com.fluxora.dto.request.RecurrenceRequest;
import com.fluxora.enums.RecurrenceEndType;
import com.fluxora.enums.RecurrenceFrequency;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

public class RecurrenceRequestValidator implements ConstraintValidator<ValidRecurrenceRequest, RecurrenceRequest> {

    @Override
    public boolean isValid(RecurrenceRequest request, ConstraintValidatorContext context) {
        if (request == null) {
            return true;
        }

        boolean valid = true;

        context.disableDefaultConstraintViolation();

        if (!isValidEndConfiguration(request)) {
            addViolation(context, "Invalid recurrence end configuration");
            valid = false;
        }

        if (!isValidWeekDays(request)) {
            addViolation(context, "Invalid recurrence weekdays configuration");
            valid = false;
        }

        return valid;
    }

    private boolean isValidEndConfiguration(RecurrenceRequest request) {
        RecurrenceEndType endType = request.endType();

        if (endType == null) {
            return true;
        }

        return switch (endType) {
            case NEVER -> request.endDate() == null && request.maxOccurrences() == null;

            case AFTER_OCCURRENCES -> request.maxOccurrences() != null && request.endDate() == null;

            case ON_DATE -> request.endDate() != null && request.maxOccurrences() == null;
        };
    }

    private boolean isValidWeekDays(RecurrenceRequest request) {
        RecurrenceFrequency frequency = request.frequency();

        if (frequency == null) {
            return true;
        }

        boolean hasWeekDays = request.weekDays() != null && !request.weekDays().isEmpty();

        return switch (frequency) {
            case WEEKLY -> hasWeekDays;
            case DAILY, MONTHLY -> !hasWeekDays;
        };
    }

    private void addViolation(ConstraintValidatorContext context, String message) {
        context.buildConstraintViolationWithTemplate(message).addConstraintViolation();
    }
}
