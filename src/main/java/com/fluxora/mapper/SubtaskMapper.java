package com.fluxora.mapper;

import com.fluxora.dto.response.SubtaskResponse;
import com.fluxora.entity.Task;

public class SubtaskMapper {

    private SubtaskMapper(){}

    public static SubtaskResponse toResponse(Task task){
        return new SubtaskResponse(
                task.getId(),
                task.getTitle(),
                task.getDescription(),
                task.getStatus(),
                task.getPriority(),
                task.getDueDate(),
                task.getParentTask() != null ? task.getParentTask().getId() : null,
                task.getAssignee() != null ? task.getAssignee().getId() : null,
                task.getCreatedAt(),
                task.getUpdateAt(),
                task.getCompletedAt()
        );
    }
}
