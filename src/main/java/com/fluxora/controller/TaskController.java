package com.fluxora.controller;

import com.fluxora.dto.request.RecurrenceUpdateRequest;
import com.fluxora.dto.request.TaskRequest;
import com.fluxora.dto.response.TaskResponse;
import com.fluxora.dto.response.TaskStatisticsResponse;
import com.fluxora.entity.Task;
import com.fluxora.enums.RecurrenceCancellationScope;
import com.fluxora.enums.TaskPriority;
import com.fluxora.enums.TaskStatus;
import com.fluxora.service.CategoryService;
import com.fluxora.service.TaskService;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.util.Set;

@RestController
@RequestMapping("/api")
public class TaskController {
    private final TaskService taskService;
    private final CategoryService categoryService;

    public TaskController(TaskService taskService, CategoryService categoryService) {
        this.taskService = taskService;
        this.categoryService = categoryService;
    }

    @PostMapping("/projects/{projectId}/tasks")
    public ResponseEntity<TaskResponse> create(@PathVariable Long projectId,
                                               @Valid @RequestBody TaskRequest request,
                                               Authentication authentication){
        Task task = taskService.create(
                projectId,
                request.title(),
                request.description(),
                request.status(),
                request.priority(),
                request.dueDate(),
                request.dueTime(),
                request.assigneeId(),
                request.recurrence(),
                request.dependencyTaskIds(),
                authentication.getName());

        return ResponseEntity.status(HttpStatus.CREATED).body(TaskResponse.from(task));
    }
    @GetMapping("/projects/{projectId}/tasks")
    public ResponseEntity<Page<TaskResponse>> findAll(
            @PathVariable Long projectId,
            @RequestParam(required = false) TaskStatus status,
            @RequestParam(required = false) TaskPriority priority,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dueDateFrom,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dueDateTo,
            @RequestParam(required = false) Long categoryId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(defaultValue = "createdAt") String sortBy,
            @RequestParam(defaultValue = "desc") String direction,
            Authentication authentication
    ){
        if(page < 0 || size < 1){
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Page must be non-negative and size must be greater than zero");
        }

        Sort.Direction sortDirection;

        try{
            sortDirection = Sort.Direction.fromString(direction);
        } catch (IllegalArgumentException exception){
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid sort direction: "+ direction);
        }

        Set<String> allowedSortFields = Set.of(
                "title",
                "status",
                "priority",
                "dueDate",
                "createdAt",
                "updatedAt",
                "completedAt"
        );
        if (!allowedSortFields.contains(sortBy)){
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid sort field: "+ sortBy);
        }

        Pageable pageable = PageRequest.of(page, size, Sort.by(sortDirection, sortBy));

        Page<TaskResponse> tasks = taskService.findAll(
                projectId,
                authentication.getName(),
                status,
                priority,
                dueDateFrom,
                dueDateTo,
                categoryId,
                pageable
                )
                .map(TaskResponse::from);
        return ResponseEntity.ok(tasks);
    }
    @GetMapping("/tasks/{id}")
    public ResponseEntity<TaskResponse> findById(@PathVariable Long id, Authentication authentication){
        Task task = taskService.findById(id, authentication.getName());

        return ResponseEntity.ok(TaskResponse.from(task));
    }
    @GetMapping("/tasks/overdue")
    public ResponseEntity<Page<TaskResponse>> findOverdueTasks(Authentication authentication, Pageable pageable){
        Page<TaskResponse> tasks = taskService.findOverdueTasks(authentication.getName(), pageable)
                .map(TaskResponse::from);

        return ResponseEntity.ok(tasks);
    }
    @GetMapping("/tasks/due-today")
    public ResponseEntity<Page<TaskResponse>> findTaskDueDate(Authentication authentication, Pageable pageable){
        Page<TaskResponse> tasks = taskService.findTasksDueDate(authentication.getName(), pageable)
                .map(TaskResponse::from);

        return ResponseEntity.ok(tasks);
    }
    @GetMapping("/tasks/upcoming")
    public ResponseEntity<Page<TaskResponse>> findUpComingTask(
            Authentication authentication,
            @RequestParam(defaultValue = "7") int days,
            Pageable pageable){
        Page<TaskResponse> tasks = taskService.findUpComingTask(authentication.getName(), days, pageable)
                .map(TaskResponse::from);

        return ResponseEntity.ok(tasks);
    }
    @GetMapping("/tasks/statistics")
    public ResponseEntity<TaskStatisticsResponse> findTaskStatistics(Authentication authentication){
        TaskStatisticsResponse statistics = taskService.findTaskStatistics(authentication.getName());

        return ResponseEntity.ok(statistics);
    }

    @PutMapping("/tasks/{id}")
    public ResponseEntity<TaskResponse> update(@PathVariable Long id,
                                               @Valid @RequestBody TaskRequest request,
                                               Authentication authentication){
        Task task = taskService.update(
                id,
                request.title(),
                request.description(),
                request.status(),
                request.priority(),
                request.dueDate(),
                request.dueTime(),
                request.assigneeId(),
                authentication.getName());

        return ResponseEntity.ok(TaskResponse.from(task));
    }

    @PatchMapping("/tasks/{id}/recurrence")
    public ResponseEntity<TaskResponse> updateOccurrence(
            @PathVariable Long id,
            @Valid @RequestBody RecurrenceUpdateRequest request,
            Authentication authentication
            ) {
        Task task = taskService.updateOccurrence(id, request, authentication.getName());

        return ResponseEntity.ok(TaskResponse.from(task));
    }

    @PatchMapping("/tasks/{id}/complete")
    public ResponseEntity<TaskResponse> complete(@PathVariable Long id, Authentication authentication){
        Task task = taskService.complete(id, authentication.getName());

        return ResponseEntity.ok(TaskResponse.from(task));
    }
    @PatchMapping("/tasks/{id}/reopen")
    public ResponseEntity<TaskResponse> reopen(@PathVariable Long id, Authentication authentication){
        Task task = taskService.reopen(id, authentication.getName());

        return ResponseEntity.ok(TaskResponse.from(task));
    }
    @PatchMapping("/tasks/{id}/cancel")
    public ResponseEntity<TaskResponse> cancel(
            @PathVariable Long id,
            @RequestParam(required = false) RecurrenceCancellationScope scope,
            Authentication authentication){
        Task task = taskService.cancel(id, authentication.getName(), scope);

        return ResponseEntity.ok(TaskResponse.from(task));
    }
    @DeleteMapping("/tasks/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id, Authentication authentication){
        taskService.delete(id, authentication.getName());

        return ResponseEntity.noContent().build();
    }
    @PutMapping("/tasks/{tasksId}/categories/{categoryId}")
    public ResponseEntity<Void> addCategory(
            @PathVariable Long tasksId,
            @PathVariable Long categoryId,
            Authentication authentication){
        categoryService.addToTask(tasksId, categoryId, authentication.getName());

        return ResponseEntity.noContent().build();
    }
    @DeleteMapping("/tasks/{tasksId}/categories/{categoryId}")
    public ResponseEntity<Void> removeCategory(
            @PathVariable Long tasksId,
            @PathVariable Long categoryId,
            Authentication authentication){
        categoryService.removeFromTask(tasksId, categoryId, authentication.getName());

        return ResponseEntity.noContent().build();
    }
}
