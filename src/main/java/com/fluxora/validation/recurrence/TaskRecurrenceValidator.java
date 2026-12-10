package com.fluxora.validation.recurrence;

import com.fluxora.dto.request.TaskRequest;
import com.fluxora.enums.TaskStatus;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

public class TaskRecurrenceValidator implements ConstraintValidator<ValidTaskRecurrence, TaskRequest> {

    @Override
    public boolean isValid(TaskRequest request, ConstraintValidatorContext context) {
        if (request == null || request.recurrence() == null) {
            return true;
        }

        boolean valid = true;

        context.disableDefaultConstraintViolation();

        if (request.dueDate() == null) {
            context.buildConstraintViolationWithTemplate(
                    "Due date is mandatory for recurring tasks"
            )
                    .addPropertyNode("dueDate")
                    .addConstraintViolation();

            valid = false;
        }

        if (request.dueDate() != null
        && request.recurrence().startDate() != null
        && !request.dueDate().equals(request.recurrence().startDate())) {
            context.buildConstraintViolationWithTemplate(
                    "Task due date must match recurrence start date"
            )
                    .addPropertyNode("dueDate")
                    .addConstraintViolation();

            valid = false;
        }

        if (request.status() == TaskStatus.DONE
        || request.status() == TaskStatus.CANCELED) {
            context.buildConstraintViolationWithTemplate(
                    "Recurring tasks cannot be created with DONE or CANCELED status"
            )
                    .addPropertyNode("status")
                    .addConstraintViolation();

            valid = false;
        }

        return valid;
    }
}
