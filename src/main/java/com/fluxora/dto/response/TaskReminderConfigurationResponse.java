package com.fluxora.dto.response;

import com.fluxora.enums.TaskReminderType;

import java.util.List;

public record TaskReminderConfigurationResponse(

        List<TaskReminderResponse> reminders,
        List<TaskReminderType> unavailableTypes
) {
}
