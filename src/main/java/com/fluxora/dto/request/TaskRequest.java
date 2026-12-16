package com.fluxora.dto.request;

import com.fluxora.enums.TaskPriority;
import com.fluxora.enums.TaskStatus;
import com.fluxora.validation.recurrence.ValidTaskRecurrence;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

@ValidTaskRecurrence
public record TaskRequest(
    @NotBlank(message = "The title is mandatory.")
    @Size(max = 150, message = "The title must have a maximum of 150 characters.")
    String title,

    @Size(max = 1000, message = "The description must be a maximum of 1,000 characters.")
    String description,

    TaskStatus status,

    TaskPriority priority,

    LocalDate dueDate,

    LocalTime dueTime,

    Long assigneeId,

    @Valid
    RecurrenceRequest recurrence,

    List<@NotNull(message = "Dependency task ID cannot be null") Long> dependencyTaskIds
){
    public TaskRequest(String title, String description){
        this(title, description, null, null, null,null,null,null,null);
    }
}
