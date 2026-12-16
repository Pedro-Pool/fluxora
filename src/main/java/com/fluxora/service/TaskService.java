package com.fluxora.service;

import com.fluxora.dto.request.RecurrenceRequest;
import com.fluxora.dto.request.RecurrenceUpdateRequest;
import com.fluxora.dto.response.TaskStatisticsResponse;
import com.fluxora.entity.*;
import com.fluxora.enums.*;
import com.fluxora.repository.*;
import com.fluxora.exception.TaskNotFoundException;
import com.fluxora.service.recurrence.RecurrenceService;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityNotFoundException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.*;

@Service
@Transactional(readOnly = true)
public class TaskService {
    private final TaskRepository taskRepository;
    private final UserRepository userRepository;
    private final TaskHistoryRepository taskHistoryRepository;
    private final ProjectMemberRepository projectMemberRepository;
    private final RecurrenceSeriesRepository recurrenceSeriesRepository;
    private final RecurrenceService recurrenceService;
    private final TaskReminderRepository taskReminderRepository;
    private final TaskReminderService taskReminderService;
    private final TaskDependencyRepository taskDependencyRepository;
    private final ProjectRepository projectRepository;
    private final NotificationService notificationService;
    private final EntityManager entityManager;

    public TaskService(TaskRepository taskRepository,
                       UserRepository userRepository,
                       TaskHistoryRepository taskHistoryRepository,
                       ProjectMemberRepository projectMemberRepository,
                       RecurrenceSeriesRepository recurrenceSeriesRepository,
                       RecurrenceService recurrenceService,
                       TaskReminderRepository taskReminderRepository,
                       TaskReminderService taskReminderService,
                       TaskDependencyRepository taskDependencyRepository,
                       ProjectRepository projectRepository,
                       NotificationService notificationService,
                       EntityManager entityManager){

        this.userRepository = userRepository;
        this.taskRepository = taskRepository;
        this.taskHistoryRepository = taskHistoryRepository;
        this.projectMemberRepository = projectMemberRepository;
        this.recurrenceSeriesRepository = recurrenceSeriesRepository;
        this.recurrenceService = recurrenceService;
        this.taskReminderRepository = taskReminderRepository;
        this.taskReminderService = taskReminderService;
        this.taskDependencyRepository = taskDependencyRepository;
        this.projectRepository = projectRepository;
        this.notificationService = notificationService;
        this.entityManager = entityManager;
    }
    public Page<Task> findAll(
            Long projectId,
            String email,
            TaskStatus status,
            TaskPriority priority,
            LocalDate dueDateFrom,
            LocalDate dueDateTo,
            Long categoryId,
            Pageable pageable){
        User user = findUserByEmail(email);

        projectMemberRepository.findByProjectIdAndUserId(projectId, user.getId())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Project not found"
                ));

        if (dueDateFrom != null && dueDateTo != null && dueDateFrom.isAfter(dueDateTo)){
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "The start date must be before or equals to the end date");
        }

        return taskRepository.findAllWithFiltersByProjectMember(
                projectId,
                user.getId(),
                status,
                priority,
                dueDateFrom,
                dueDateTo,
                categoryId,
                pageable);
    }
    public Task findById(Long id, String email){
        User user = findUserByEmail(email);

        return findTaskByIdAndMember(id, user.getId());
    }
    public Page<Task> findOverdueTasks(String email, Pageable pageable){
        User user = findUserByEmail(email);

        return taskRepository.findOverdueTasksByProjectMember(
                user.getId(),
                LocalDate.now(),
                List.of(TaskStatus.DONE, TaskStatus.CANCELED),
                pageable
        );
    }
    public Page<Task> findTasksDueDate(String email, Pageable pageable){
        User user = findUserByEmail(email);

        return taskRepository.findTasksDueTodayByProjectMember(
                user.getId(),
                LocalDate.now(),
                List.of(TaskStatus.DONE, TaskStatus.CANCELED),
                pageable
        );
    }
    public Page<Task> findUpComingTask(String email, int days, Pageable pageable){
        if(days <= 0){
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Days must be greater than zero");
        }

        User user = findUserByEmail(email);

        LocalDate today = LocalDate.now();
        LocalDate endDate = today.plusDays(days);

        return taskRepository.findUpcomingTasksByProjectMember(
                user.getId(),
                today,
                endDate,
                List.of(TaskStatus.DONE, TaskStatus.CANCELED),
                pageable
        );
    }
    public TaskStatisticsResponse findTaskStatistics(String email){
        User user = findUserByEmail(email);

        return taskRepository.findTaskStatistics(user.getId());
    }

    @Transactional
    public Task create(Long projectId,
                       String title,
                       String description,
                       TaskStatus status,
                       TaskPriority priority,
                       LocalDate dueDate,
                       LocalTime dueTime,
                       Long assigneeId,
                       RecurrenceRequest recurrence,
                       List<Long> dependencyTaskIds,
                       String email){

        User user = findUserByEmail(email);
        ProjectMember membership = projectMemberRepository
                .findByProjectIdAndUserId(projectId, user.getId())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Project not found"
                ));

        Project project = membership.getProject();

        projectRepository.findByIdForUpdate(projectId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Project not found"
                ));

        List<Task> dependencies = new ArrayList<>();

        if (dependencyTaskIds != null && !dependencyTaskIds.isEmpty()) {
            if (new HashSet<>(dependencyTaskIds).size() != dependencyTaskIds.size()) {
                throw new ResponseStatusException(
                        HttpStatus.CONFLICT,
                        "Duplicate dependencies are not allowed"
                );
            }

            for (Long dependencyTaskId : dependencyTaskIds) {
                Task dependency = taskRepository.findByIdAndProjectMemberUserId(dependencyTaskId, user.getId())
                        .orElseThrow(() -> new ResponseStatusException(
                                HttpStatus.NOT_FOUND,
                                "Dependency task not found"
                        ));

                entityManager.refresh(dependency);

                if (!dependency.getProject().getId().equals(projectId)) {
                    throw new ResponseStatusException(
                            HttpStatus.CONFLICT,
                            "Tasks must belong to the same project"
                    );
                }

                dependencies.add(dependency);
            }
        }

        boolean hasPendingDependencies = dependencies.stream()
                .anyMatch(dependency -> dependency.getStatus() != TaskStatus.DONE);

        if (hasPendingDependencies && (status == TaskStatus.IN_PROGRESS || status == TaskStatus.DONE)) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Task cannot be created with pending dependencies in this status"
            );
        }

        if (assigneeId == null) {
            throw new IllegalArgumentException("The assignee is mandatory");
        }

        User assignee = findAssigneeForProject(assigneeId, projectId);

        Task task = new Task(title, description);
        task.assignTo(project);
        task.setCreatedBy(user);
        task.assignTo(assignee);
        task.updatePlanning(status, priority, dueDate, dueTime);

        task.updateTimezone(user.getTimezone());

        if (status == TaskStatus.DONE){
            task.completed();
        }else if (status == TaskStatus.CANCELED){
            task.cancel();
        }

        if (recurrence != null) {
            if (status == TaskStatus.DONE || status == TaskStatus.CANCELED) {
                throw new IllegalArgumentException(
                        "Recurring tasks cannot be created with DONE or CANCELED status");
            }

            if (dueDate == null) {
                throw new IllegalArgumentException("Due date is mandatory for recurring tasks");
            }
            if (!dueDate.equals(recurrence.startDate())) {
                throw new IllegalArgumentException("Task due date must match recurrence start date");
            }

            RecurrenceSeries recurrenceSeries = new RecurrenceSeries(
                    project,
                    user,
                    recurrence.frequency(),
                    recurrence.intervalValue(),
                    recurrence.startDate(),
                    recurrence.startTime(),
                    recurrence.timezone(),
                    recurrence.endType(),
                    recurrence.endDate(),
                    recurrence.maxOccurrences(),
                    recurrence.weekDays()
            );

            task.updateTimezone(recurrence.timezone());

            recurrenceSeries = recurrenceSeriesRepository.save(recurrenceSeries);

            task.associateWithRecurrenceSeries(recurrenceSeries, 1);
        }

        Task savedTask = taskRepository.save(task);

        if (!dependencies.isEmpty()) {
            List<TaskDependency> taskDependencies = dependencies.stream()
                    .map(dependency -> new TaskDependency(savedTask, dependency))
                    .toList();

            taskDependencyRepository.saveAll(taskDependencies);
        }

        TaskHistory history = new TaskHistory(
                savedTask.getProject(),
                savedTask,
                user,
                TaskHistoryAction.CREATED,
                null,
                null,
                null
        );

        taskHistoryRepository.save(history);

        return savedTask;
    }

    @Transactional
    public Task update(Long id,
                       String title,
                       String description,
                       TaskStatus status,
                       TaskPriority priority,
                       LocalDate dueDate,
                       LocalTime dueTime,
                       Long assigneeId,
                       String email){

        User user = findUserByEmail(email);
        Task task = findTaskByIdAndMember(id, user.getId());

        if (status != null && !Objects.equals(task.getStatus(), status)) {
            projectRepository.findByIdForUpdate(task.getProject().getId())
                    .orElseThrow(() -> new ResponseStatusException(
                            HttpStatus.NOT_FOUND,
                            "Project not found"
                    ));

            entityManager.flush();

            if (status == TaskStatus.IN_PROGRESS || status == TaskStatus.DONE) {
                validateTaskDependencies(task, status);
            }
        }

        User assignee = assigneeId != null
                ? findAssigneeForProject(assigneeId, task.getProject().getId()) : task.getAssignee();

        String oldTitle = task.getTitle();
        String oldDescription = task.getDescription();

        TaskPriority oldPriority = task.getPriority();
        LocalDate oldDueDate = task.getDueDate();
        LocalTime oldDueTime = task.getDueTime();

        Long oldAssigneeId = task.getAssignee() != null ? task.getAssignee().getId() : null;

        TaskStatus oldStatus = task.getStatus();

        task.assignTo(assignee);
        task.updateDetails(title, description);

        if (!oldTitle.equals(task.getTitle())){
            taskHistoryRepository.save(new TaskHistory(
                    task.getProject(),
                    task,
                    user,
                    TaskHistoryAction.UPDATED,
                    "title",
                    oldTitle,
                    task.getTitle()
            ));
        }

        if (!Objects.equals(oldDescription, task.getDescription())){
            taskHistoryRepository.save(new TaskHistory(
                    task.getProject(),
                    task,
                    user,
                    TaskHistoryAction.UPDATED,
                    "description",
                    oldDescription,
                    task.getDescription()
                    )
            );
        }

        task.updatePlanning(status, priority, dueDate, dueTime);

        if (status == TaskStatus.DONE){
            task.completed();
        }else if (status == TaskStatus.CANCELED){
            task.cancel();
        } else if (status == TaskStatus.TODO || status == TaskStatus.IN_PROGRESS){
            task.reopen();

            if (status == TaskStatus.IN_PROGRESS) {
                task.updatePlanning(status, priority, dueDate, dueTime);
            }
        }

        if (task.getStatus() == TaskStatus.DONE
        || task.getStatus() == TaskStatus.CANCELED) {
            taskReminderService.cancelPendingReminders(task);
        }

        TaskStatus newStatus = task.getStatus();

        if (!Objects.equals(oldStatus, newStatus)){
            TaskHistoryAction action;

            if (newStatus == TaskStatus.DONE){
                action = TaskHistoryAction.COMPLETED;
            } else if (newStatus == TaskStatus.CANCELED){
                action = TaskHistoryAction.CANCELED;
            } else {
                action = TaskHistoryAction.REOPENED;
            }

            taskHistoryRepository.save(new TaskHistory(
                    task.getProject(),
                    task,
                    user,
                    action,
                    "status",
                    oldStatus != null ? oldStatus.name() : null,
                    newStatus != null ? newStatus.name() : null
            ));
        }

        if (!Objects.equals(oldPriority, task.getPriority())){
            taskHistoryRepository.save(new TaskHistory(
                    task.getProject(),
                    task,
                    user,
                    TaskHistoryAction.UPDATED,
                    "priority",
                    oldPriority != null ? oldPriority.name() : null,
                    task.getPriority() != null ? task.getPriority().name() : null
            ));
        }
        if (!Objects.equals(oldDueDate, task.getDueDate())){
            taskHistoryRepository.save(
                    new TaskHistory(
                    task.getProject(),
                    task,
                    user,
                    TaskHistoryAction.UPDATED,
                    "dueDate",
                    oldDueDate != null ? oldDueDate.toString() : null,
                    task.getDueDate() != null ? task.getDueDate().toString() : null
                    )
            );
        }

        if (!Objects.equals(oldDueTime, task.getDueTime())){
            taskHistoryRepository.save(
                    new TaskHistory(
                        task.getProject(),
                        task,
                        user,
                        TaskHistoryAction.UPDATED,
                        "dueTime",
                        oldDueTime != null ? oldDueTime.toString() : null,
                        task.getDueTime() != null ? task.getDueTime().toString() : null
                    )
            );
        }

        if ((!Objects.equals(oldDueDate, task.getDueDate())
        || !Objects.equals(oldDueTime, task.getDueTime()))
        && (task.getStatus() == TaskStatus.TODO
        || task.getStatus() == TaskStatus.IN_PROGRESS)) {
            taskReminderService.reschedulePendingReminders(task);
        }

        Long newAssigneeId = task.getAssignee() != null ? task.getAssignee().getId() : null;

        if (!Objects.equals(oldAssigneeId, newAssigneeId)){
            taskHistoryRepository.save(new TaskHistory(
                    task.getProject(),
                    task,
                    user,
                    TaskHistoryAction.ASSIGNED,
                    "assignee",
                    oldAssigneeId != null ? oldAssigneeId.toString() : null,
                    newAssigneeId != null ? newAssigneeId.toString() : null
            ));
        }

        if (!Objects.equals(oldAssigneeId, newAssigneeId)) {
            taskReminderRepository.findByTaskIdAndStatus(
                    task.getId(),
                    TaskReminderStatus.PENDING
            ).forEach(reminder -> reminder.updatedRecipient(task.getAssignee()));
        }

        return task;
    }

    @Transactional
    public Task updateOccurrence(Long id, RecurrenceUpdateRequest request, String email) {
        if (request == null) {
            throw new IllegalArgumentException("Recurrence update request is required");
        }

        User user = findUserByEmail(email);
        Task task = findTaskByIdAndMember(id, user.getId());

        if (task.getRecurrenceSeries() == null) {
            throw new IllegalArgumentException("Task does not belong to a recurrence series");
        }

        recurrenceService.updateOccurrence(task, user, request);

        return taskRepository.findById(task.getId())
                .orElseThrow(() -> new EntityNotFoundException("Task not found"));
    }

    @Transactional
    public Task complete(Long id, String email){
        User user = findUserByEmail(email);
        Task task = findTaskByIdAndMember(id, user.getId());

        return changeStatusWithHistory(
                task, user, TaskHistoryAction.COMPLETED
        );
    }

    @Transactional
    public Task reopen(Long id, String email){
        User user = findUserByEmail(email);
        Task task = findTaskByIdAndMember(id, user.getId());

        return changeStatusWithHistory(
                task, user, TaskHistoryAction.REOPENED
        );
    }

    @Transactional
    public Task cancel(Long id, String email, RecurrenceCancellationScope scope){
        User user = findUserByEmail(email);
        Task task = findTaskByIdAndMember(id, user.getId());

        if (task.getRecurrenceSeries() != null) {
            if (scope == null) {
                throw new IllegalArgumentException(
                        "Cancellation scope is required for recurring tasks"
                );
            }

            recurrenceService.cancelOccurrence(task, user, scope);
        }

        return changeStatusWithHistory(
                task, user, TaskHistoryAction.CANCELED
        );
    }

    @Transactional
    public void delete(Long id, String email){
        User user = findUserByEmail(email);
        Task task = taskRepository.findByIdAndProjectMemberUserId(id, user.getId())
                .orElseThrow(() -> new TaskNotFoundException(id));

        projectRepository.findByIdForUpdate(task.getProject().getId())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Project not found"
                ));

        task = taskRepository.findByIdWithSubtasks(task.getId())
                .orElseThrow(() -> new TaskNotFoundException(id));

        Set<Long> deletedTaskIds = new HashSet<>();
        deletedTaskIds.add(task.getId());

        for (Task subtask : task.getSubtasks()) {
            deletedTaskIds.add(subtask.getId());
        }

        List<Long> dependentTaskIds =
                taskDependencyRepository.findDependentTaskIdsByDependsOnTaskIds(deletedTaskIds);

        List<TaskHistory> histories = new ArrayList<>();

        for (Task subtask : task.getSubtasks()) {
            histories.add(new TaskHistory(
                    subtask.getProject(),
                    subtask,
                    user,
                    TaskHistoryAction.DELETED,
                    null,
                    null,
                    null
            ));

            taskReminderService.cancelPendingReminders(subtask);
        }

        histories.add(new TaskHistory(
                task.getProject(),
                task,
                user,
                TaskHistoryAction.DELETED,
                null,
                null,
                null
        ));

        taskReminderService.cancelPendingReminders(task);

        taskHistoryRepository.saveAllAndFlush(histories);

        entityManager.clear();

        taskRepository.deleteById(id);
        taskRepository.flush();

        for (Long dependentTaskId : dependentTaskIds) {
            if (deletedTaskIds.contains(dependentTaskId)) {
                continue;
            }

            Task dependentTask = entityManager.find(Task.class, dependentTaskId);

            if (dependentTask == null) {
                continue;
            }

            if (dependentTask.getStatus() != TaskStatus.TODO) {
                continue;
            }

            if (dependentTask.getAssignee() == null) {
                continue;
            }

            if (!taskDependencyRepository.hasPendingDependencies(dependentTaskId)) {
                notificationService.notifyTaskUnblocked(dependentTask);
            }
        }
    }

    private User findUserByEmail(String email){
        return userRepository.findByEmail(email).orElseThrow(() -> new ResponseStatusException(
                HttpStatus.UNAUTHORIZED, "Authenticated user not found"
        ));
    }
    private Task findTaskByIdAndMember(Long id, Long userId){
        return taskRepository.findByIdAndProjectMemberUserId(id, userId)
                .orElseThrow(() -> new TaskNotFoundException(id));
    }
    private User findAssigneeForProject(Long assigneeId, Long projectId) {
        if (assigneeId == null){
            return null;
        }

        User assignee = userRepository.findById(assigneeId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Assignee not found"
                ));

        if (!projectMemberRepository.existsByProjectIdAndUserId(projectId, assigneeId)){
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Assignee must be a member of the project"
            );
        }

        return assignee;
    }
    private Task changeStatusWithHistory(
            Task task,
            User user,
            TaskHistoryAction action
    ){
        projectRepository.findByIdForUpdate(task.getProject().getId())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Project not found"
                ));

        entityManager.flush();

        if (action == TaskHistoryAction.COMPLETED) {
            validateTaskDependencies(task, TaskStatus.DONE);
        }

        TaskStatus oldStatus = task.getStatus();

        switch (action) {
            case COMPLETED -> task.completed();
            case REOPENED -> task.reopen();
            case CANCELED -> task.cancel();
            default -> throw new IllegalArgumentException("Unsupported task history action");
        }

        TaskStatus currentStatus = task.getStatus();

        if (currentStatus == TaskStatus.DONE
        || currentStatus == TaskStatus.CANCELED) {
            taskReminderService.cancelPendingReminders(task);
        }

        boolean statusChanged = !Objects.equals(oldStatus, currentStatus);

        if (action == TaskHistoryAction.COMPLETED && statusChanged) {
            entityManager.flush();
            notifyUnblockedTasks(task);
        }

        if (statusChanged){
            taskHistoryRepository.save(new TaskHistory(
                    task.getProject(),
                    task,
                    user,
                    action,
                    "status",
                    oldStatus != null ? oldStatus.name() : null,
                    currentStatus != null ? currentStatus.name() : null
            ));
        }

        if (action == TaskHistoryAction.COMPLETED
        && statusChanged
        && task.getRecurrenceSeries() != null) {
            recurrenceService.generateNextOccurrence(task, user);
        }

        return task;
    }

    private void validateTaskDependencies(Task task, TaskStatus targetStatus) {
        projectRepository.findByIdForUpdate(task.getProject().getId())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Project not found"
                ));

        entityManager.refresh(task);

        if (task.getStatus() == targetStatus) {
            return;
        }

        if ((targetStatus == TaskStatus.IN_PROGRESS
        || targetStatus == TaskStatus.DONE)
        && taskDependencyRepository.hasPendingDependencies(task.getId())) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Task has pending dependencies"
            );
        }
    }

    private void notifyUnblockedTasks(Task completedTask) {
        List<Long> dependentTaskIds = taskDependencyRepository
                .findDependentTaskIdsByDependsOnTaskIds(List.of(completedTask.getId()));

        for (Long dependentTaskId : dependentTaskIds) {
            Task dependentTask = entityManager.find(Task.class, dependentTaskId);

            if (dependentTask == null) {
                continue;
            }

            if (dependentTask.getStatus() != TaskStatus.TODO) {
                continue;
            }

            if (dependentTask.getAssignee() == null) {
                continue;
            }

            if (!taskDependencyRepository.hasPendingDependencies(dependentTaskId)) {
                notificationService.notifyTaskUnblocked(dependentTask);
            }
        }
    }
}
