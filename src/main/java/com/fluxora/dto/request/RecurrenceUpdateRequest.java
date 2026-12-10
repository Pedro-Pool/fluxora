package com.fluxora.dto.request;

import com.fluxora.enums.*;
import com.fluxora.validation.recurrence.ValidRecurrenceUpdateRequest;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.openapitools.jackson.nullable.JsonNullable;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Set;

@ValidRecurrenceUpdateRequest
public record RecurrenceUpdateRequest(

        @NotNull(message = "Update scope is mandatory")
        RecurrenceUpdateScope scope,

        JsonNullable<@Size(max = 150) String> title,

        JsonNullable<@Size(max = 1000) String> description,

        JsonNullable<TaskPriority> priority,

        JsonNullable<LocalDate> dueDate,

        JsonNullable<LocalTime> dueTime,

        JsonNullable<Long> assigneeId,

        JsonNullable<Set<Long>> categoryIds,

        JsonNullable<RecurrenceFrequency> frequency,

        JsonNullable<Integer> intervalValue,

        JsonNullable<LocalDate> startDate,

        JsonNullable<LocalTime> startTime,

        JsonNullable<String> timezone,

        JsonNullable<RecurrenceEndType> endType,

        JsonNullable<LocalDate> endDate,

        JsonNullable<Integer> maxOccurrences,

        JsonNullable<Set<RecurrenceWeekDay>> weekDays
) {
}
