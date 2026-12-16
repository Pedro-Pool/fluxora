package com.fluxora.dto.response;

import com.fluxora.entity.Task;
import com.fluxora.enums.TaskStatus;

import java.time.LocalDate;

public record TaskDependencyResponse(
        Long id,
        String title,
        TaskStatus status,
        LocalDate dueDate
) {
    public static TaskDependencyResponse from(Task task) {
        return new TaskDependencyResponse(
                task.getId(),
                task.getTitle(),
                task.getStatus(),
                task.getDueDate()
        );
    }
}
