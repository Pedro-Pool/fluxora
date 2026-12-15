package com.fluxora.dto.response;

import java.time.Instant;

public record NotificationResponse(
        Long id,
        Long taskId,
        String title,
        String message,
        Instant createdAt,
        Instant readAt,
        boolean read,
        boolean taskAvailable
) {
}
