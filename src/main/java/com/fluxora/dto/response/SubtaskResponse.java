package com.fluxora.dto.response;

import com.fluxora.enums.TaskPriority;
import com.fluxora.enums.TaskStatus;

import java.time.LocalDate;
import java.time.LocalDateTime;

public record SubtaskResponse(
        Long id,
        String title,
        String description,
        TaskStatus status,
        TaskPriority priority,
        LocalDate dueDate,
        Long parentTaskId,
        Long assigneeId,
        LocalDateTime createdAt,
        LocalDateTime updatedAt,
        LocalDateTime completedAt

) {
}
