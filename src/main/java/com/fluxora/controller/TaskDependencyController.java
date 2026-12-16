package com.fluxora.controller;


import com.fluxora.dto.response.TaskDependencyResponse;
import com.fluxora.dto.response.TaskDependencyStatusResponse;
import com.fluxora.service.TaskDependencyService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/projects/{projectId}/tasks/{taskId}/dependencies")
public class TaskDependencyController {

    private final TaskDependencyService taskDependencyService;

    public TaskDependencyController(TaskDependencyService taskDependencyService) {
        this.taskDependencyService = taskDependencyService;
    }

    @PostMapping("/{dependsOnTaskId}")
    public ResponseEntity<Void> addDependency(
            @PathVariable Long projectId,
            @PathVariable Long taskId,
            @PathVariable Long dependsOnTaskId,
            Authentication authentication
    ) {
        taskDependencyService.addDependency(
                authentication.getName(),
                projectId,
                taskId,
                dependsOnTaskId
        );

        return ResponseEntity.status(HttpStatus.CREATED).build();
    }

    @DeleteMapping("/{dependsOnTaskId}")
    public ResponseEntity<Void> removeDependency(
            @PathVariable Long projectId,
            @PathVariable Long taskId,
            @PathVariable Long dependsOnTaskId,
            Authentication authentication
    ) {
        taskDependencyService.removeDependency(
                authentication.getName(),
                projectId,
                taskId,
                dependsOnTaskId
        );

        return ResponseEntity.noContent().build();
    }

    @GetMapping
    public ResponseEntity<Page<TaskDependencyResponse>> findDependencies(
            @PathVariable Long projectId,
            @PathVariable Long taskId,
            Authentication authentication,
            Pageable pageable
    ) {
        Page<TaskDependencyResponse> dependencies = taskDependencyService.findDependencies(
                authentication.getName(),
                projectId,
                taskId,
                pageable
        );

        return ResponseEntity.ok(dependencies);
    }

    @GetMapping("/dependents")
    public ResponseEntity<Page<TaskDependencyResponse>> findDependents(
            @PathVariable Long projectId,
            @PathVariable Long taskId,
            Authentication authentication,
            Pageable pageable
    ) {
        Page<TaskDependencyResponse> dependents = taskDependencyService.findDependents(
                authentication.getName(),
                projectId,
                taskId,
                pageable
        );

        return ResponseEntity.ok(dependents);
    }

    @GetMapping("/dependency-status")
    public ResponseEntity<TaskDependencyStatusResponse> getDependencyStatus(
            @PathVariable Long projectId,
            @PathVariable Long taskId,
            Authentication authentication
    ) {
        TaskDependencyStatusResponse status = taskDependencyService
                .getDependencyStatus(authentication.getName(), projectId, taskId);

        return ResponseEntity.ok(status);
    }
}
