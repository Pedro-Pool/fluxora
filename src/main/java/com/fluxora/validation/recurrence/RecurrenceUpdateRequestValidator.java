package com.fluxora.validation.recurrence;

import com.fluxora.dto.request.RecurrenceUpdateRequest;
import com.fluxora.enums.RecurrenceEndType;
import com.fluxora.enums.RecurrenceFrequency;
import com.fluxora.enums.RecurrenceUpdateScope;
import com.fluxora.enums.RecurrenceWeekDay;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import org.openapitools.jackson.nullable.JsonNullable;

import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Set;

public class RecurrenceUpdateRequestValidator implements
        ConstraintValidator<ValidRecurrenceUpdateRequest, RecurrenceUpdateRequest> {

    @Override
    public boolean isValid(RecurrenceUpdateRequest request, ConstraintValidatorContext context) {
        if (request == null) {
            return true;
        }
        if (request.scope() == null) {
            return true;
        }

        boolean valid = true;

        context.disableDefaultConstraintViolation();

        if (!isValidTaskFields(request, context)) {
            valid = false;
        }

        if (request.scope() == RecurrenceUpdateScope.THIS_OCCURRENCE) {
            if (!isValidSingleOccurrenceScope(request, context)) {
                valid = false;
            }
        } else if (request.scope() == RecurrenceUpdateScope.THIS_AND_FUTURE) {
            if (!isValidFutureScope(request, context)) {
                valid = false;
            }
        }

        return valid;
    }

    private boolean isValidTaskFields(RecurrenceUpdateRequest request, ConstraintValidatorContext context) {
        boolean valid = true;

        if (isPresent(request.title())) {
            String title = request.title().get();

            if (title == null || title.isBlank() || title.length() > 150) {
                addViolation(context, "title",
                        "Title must not be null or blank and must have at most 150 characters");
                valid = false;
            }
        }

        if (isPresent(request.description())) {
            String description = request.description().get();

            if (description != null && description.length() > 1000) {
                addViolation(context, "description",
                        "Description must have at most 1,000 characters");
                valid = false;
            }
        }

        if (isPresent(request.priority()) && request.priority().get() == null) {
            addViolation(context, "priority",
                    "Priority cannot be null");
            valid = false;
        }

        if (isPresent(request.dueDate()) && request.dueDate().get() == null) {
            addViolation(context, "dueDate",
                    "Due date cannot be null");
            valid = false;
        }

        if (isPresent(request.assigneeId()) && request.assigneeId().get() == null) {
            addViolation(context, "assigneeId",
                    "Assignee cannot be null");
            valid = false;
        }

        if (isPresent(request.categoryIds()) && request.categoryIds().get() == null) {
            addViolation(context, "categoryIds",
                    "Category IDs cannot be null; use an empty set to remove all categories");
            valid = false;
        }

        return valid;
    }

    private boolean isValidSingleOccurrenceScope(RecurrenceUpdateRequest request, ConstraintValidatorContext context) {
        boolean valid = true;

        if (isPresent(request.frequency())
        || isPresent(request.intervalValue())
        || isPresent(request.startDate())
        || isPresent(request.startTime())
        || isPresent(request.timezone())
        || isPresent(request.endType())
        || isPresent(request.endDate())
        || isPresent(request.maxOccurrences())
        || isPresent(request.weekDays())) {
            addViolation(context, "scope",
                    "Recurrence configuration cannot be changed when scope is THIS_OCCURRENCE");

            valid = false;
        }

        return valid;
    }

    private boolean isValidFutureScope(RecurrenceUpdateRequest request, ConstraintValidatorContext context) {
        boolean valid = true;

        if (isPresent(request.frequency()) && request.frequency().get() == null) {
            addViolation(context, "frequency",
                    "Recurrence frequency cannot be null");
            valid = false;
        }

        if (isPresent(request.intervalValue())) {
            Integer intervalValue = request.intervalValue().get();

            if (intervalValue == null || intervalValue <= 0) {
                addViolation(context, "intervalValue",
                        "Recurrence interval must be greater than zero");
                valid = false;
            }
        }

        if (isPresent(request.startDate())) {
            LocalDate startDate = request.startDate().get();

            if (startDate == null || startDate.isBefore(LocalDate.now())) {
                addViolation(context, "startDate",
                        "Recurrence start date cannot be null or in the past");
                valid = false;
            }
        }

        if (isPresent(request.timezone())) {
            String timezone = request.timezone().get();

            if (!isValidTimezone(timezone)) {
                addViolation(context, "timezone",
                        "Timezone must be a valid IANA timezone");
                valid = false;
            }
        }

        if (isPresent(request.endType())&& request.endType().get() == null) {
            addViolation(context, "endType",
                    "Recurrence end type cannot be null");

            valid = false;
        }

        if (isPresent(request.maxOccurrences())) {
            Integer maxOccurrences = request.maxOccurrences().get();

            if (maxOccurrences != null && maxOccurrences <= 0) {
                addViolation(context, "maxOccurrences",
                        "Maximum occurrences must be greater than zero");
            }
        }

        if (!isValidWeek(request, context)) {
            valid = false;
        }

        if (!isValidEndConfiguration(request, context)) {
            valid = false;
        }

        if (!isValidEndDate(request, context)) {
            valid = false;
        }

        return valid;
    }

    private boolean isValidWeek(RecurrenceUpdateRequest request, ConstraintValidatorContext context) {
        if (!isPresent(request.weekDays())) {
            return true;
        }

        Set<RecurrenceWeekDay> weekDays = request.weekDays().get();

        if (weekDays == null) {
            addViolation(context, "weekDays",
                    "Weekdays cannot be null");
            return false;
        }

        if (!isPresent(request.frequency())
        || request.frequency().get() == null) {
            return true;
        }

        RecurrenceFrequency frequency = request.frequency().get();

        boolean hasWeekDays = !weekDays.isEmpty();

        boolean valid = switch (frequency) {
            case WEEKLY -> hasWeekDays;
            case DAILY, MONTHLY -> !hasWeekDays;
        };

        if (!valid) {
            addViolation(context, "weekDays",
                    "Invalid weekdays configuration for the selected frequency");
        }

        return valid;
    }

    private boolean isValidEndConfiguration(RecurrenceUpdateRequest request, ConstraintValidatorContext context) {
        if (!isPresent(request.endType())|| request.endType().get() == null) {
            return true;
        }

        RecurrenceEndType endType = request.endType().get();

        boolean valid = true;

        switch (endType) {
            case NEVER -> {
                if (hasNonNullValue(request.endDate())
                || hasNonNullValue(request.maxOccurrences())) {
                    addViolation(context, "endType",
                            "NEVER recurrence cannot have an end date or maximum occurrences");

                    valid = false;
                }
            }
            case AFTER_OCCURRENCES -> {
                if (isPresent(request.endDate())
                && request.endDate().get() != null) {
                    addViolation(context, "endDate",
                            "AFTER_OCCURRENCES cannot have an end date");

                    valid = false;
                }

                if (isPresent(request.maxOccurrences())
                && (request.maxOccurrences().get() == null
                || request.maxOccurrences().get() <= 0)) {
                    addViolation(context, "maxOccurrences",
                            "AFTER_OCCURRENCES requires a positive maximum occurrence count");

                    valid = false;
                }
            }
            case ON_DATE -> {
                if (isPresent(request.maxOccurrences())
                && request.maxOccurrences().get() != null) {
                    addViolation(context, "maxOccurrences",
                            "ON_DATE cannot have a maximum occurrence count");

                    valid = false;
                }

                if (isPresent(request.endDate())
                && request.endDate().get() == null) {
                    addViolation(context, "endDate",
                            "ON_DATE requires an end date");

                    valid = false;
                }
            }
        }

        return valid;
    }

    private boolean isValidEndDate(RecurrenceUpdateRequest request, ConstraintValidatorContext context) {
        if (!isPresent(request.startDate())
        || !isPresent(request.endDate())) {
            return true;
        }

        LocalDate startDate = request.startDate().get();
        LocalDate endDate = request.endDate().get();

        if (startDate == null || endDate == null) {
            return true;
        }

        if (endDate.isBefore(startDate)) {
            addViolation(context, "endDate",
                    "Recurrence end date cannot be before its start date");

            return false;
        }

        return true;
    }

    private boolean isValidTimezone(String timezone) {
        if (timezone == null || timezone.isBlank()) {
            return false;
        }

        try {
            ZoneId.of(timezone);
            return true;
        } catch (DateTimeException exception) {
            return false;
        }
    }

    private boolean isPresent(JsonNullable<?> value) {
        return value != null && value.isPresent();
    }

    private boolean hasNonNullValue(JsonNullable<?> value) {
        return isPresent(value) && value.get() != null;
    }

    private void addViolation(
            ConstraintValidatorContext context,
            String property,
            String message
    ) {
        context.buildConstraintViolationWithTemplate(message)
                .addPropertyNode(property)
                .addConstraintViolation();
    }
}
