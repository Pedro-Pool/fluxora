package com.fluxora.dto.request;

import com.fluxora.enums.RecurrenceEndType;
import com.fluxora.enums.RecurrenceFrequency;
import com.fluxora.enums.RecurrenceWeekDay;
import com.fluxora.validation.recurrence.ValidRecurrenceRequest;
import com.fluxora.validation.recurrence.ValidRecurrenceStartDate;
import com.fluxora.validation.recurrence.ValidTimezone;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Set;

@ValidRecurrenceRequest
public record RecurrenceRequest(
        @NotNull(message = "Recurrence frequency is mandatory")
        RecurrenceFrequency frequency,

        @NotNull(message = "Recurrence interval is mandatory")
        @Positive(message = "Recurrence interval must be greater than zero")
        Integer intervalValue,

        @NotNull(message = "Start date is mandatory")
        @ValidRecurrenceStartDate
        LocalDate startDate,

        LocalTime startTime,

        @NotBlank(message = "Timezone is mandatory")
        @ValidTimezone
        String timezone,

        @NotNull(message = "Recurrence end type is mandatory")
        RecurrenceEndType endType,

        LocalDate endDate,

        @Positive(message = "Maximum occurrences must be greater than zero")
        Integer maxOccurrences,

        Set<RecurrenceWeekDay> weekDays
) {
}
