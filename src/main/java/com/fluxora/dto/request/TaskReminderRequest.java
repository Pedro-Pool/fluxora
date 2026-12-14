package com.fluxora.dto.request;

import com.fluxora.enums.TaskReminderType;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.Set;

public record TaskReminderRequest(

        @NotNull
        @Size(max = 8)
        Set<@NotNull TaskReminderType> reminderTypes
) {
}
