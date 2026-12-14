package com.fluxora.dto.response;

import com.fluxora.enums.TaskReminderStatus;
import com.fluxora.enums.TaskReminderType;

import java.time.Instant;

public record TaskReminderResponse(
        Long id,
        TaskReminderType reminderType,
        Instant sendAt,
        TaskReminderStatus status,
        Instant createdAt,
        Instant sentAt
) {
}
