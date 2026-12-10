package com.fluxora.dto.request;

import com.fluxora.enums.TaskPriority;
import com.fluxora.enums.TaskStatus;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public record SubtaskUpdateRequest(

        @NotBlank(message = "Title is required")
        @Size(max = 150, message = "Title must have at most 150 characters")
        String title,

        @Size(max = 1000, message = "Description must have at most 1000 characters")
        String description,

        TaskStatus status,

        TaskPriority priority,

        LocalDate dueDate,

        Long assigneeId
) {
}
