package com.fluxora.service;

import com.fluxora.dto.response.TaskDependencyResponse;
import com.fluxora.dto.response.TaskDependencyStatusResponse;
import com.fluxora.entity.Task;
import com.fluxora.entity.TaskDependency;
import com.fluxora.entity.User;
import com.fluxora.enums.TaskStatus;
import com.fluxora.repository.ProjectRepository;
import com.fluxora.repository.TaskDependencyRepository;
import com.fluxora.repository.TaskRepository;
import com.fluxora.repository.UserRepository;
import jakarta.persistence.EntityManager;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import org.springframework.data.domain.Pageable;

@Service
@Transactional(readOnly = true)
public class TaskDependencyService {

    private final TaskDependencyRepository taskDependencyRepository;
    private final TaskRepository taskRepository;
    private final ProjectRepository projectRepository;
    private final NotificationService notificationService;
    private final UserRepository userRepository;
    private final EntityManager entityManager;

    public TaskDependencyService(
            TaskDependencyRepository taskDependencyRepository,
            TaskRepository taskRepository,
            ProjectRepository projectRepository,
            NotificationService notificationService,
            UserRepository userRepository,
            EntityManager entityManager) {
        this.taskDependencyRepository = taskDependencyRepository;
        this.taskRepository = taskRepository;
        this.projectRepository = projectRepository;
        this.notificationService = notificationService;
        this.userRepository = userRepository;
        this.entityManager = entityManager;
    }

    @Transactional
    public TaskDependency addDependency(
            String email,
            Long projectId,
            Long taskId,
            Long dependsOnTaskId
    ) {
        if (taskId.equals(dependsOnTaskId)) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "A task cannot depend on itself"
            );
        }

        Long userId = findUserByEmail(email).getId();

        Task[] tasks = validateTasksAndLockProject(userId, projectId, taskId, dependsOnTaskId);

        Task task = tasks[0];
        Task dependsOnTask = tasks[1];

        if (task.getStatus() == TaskStatus.DONE
        && dependsOnTask.getStatus() != TaskStatus.DONE) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "A completed task can only depend on completed tasks"
            );
        }

        if (taskDependencyRepository.existsByTaskIdAndDependsOnTaskId(taskId, dependsOnTaskId)) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "This dependency already exists"
            );
        }

        if (taskDependencyRepository.hasTransitiveDependency(dependsOnTaskId, taskId)) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "This dependency would create a cycle"
            );
        }

        TaskDependency dependency = new TaskDependency(task, dependsOnTask);

        return taskDependencyRepository.save(dependency);
    }

    @Transactional
    public void removeDependency(
            String email,
            Long projectId,
            Long taskId,
            Long dependsOnTaskId
    ) {
        Long userId = findUserByEmail(email).getId();

        Task[] tasks = validateTasksAndLockProject(userId, projectId, taskId, dependsOnTaskId);

        Task task = tasks[0];

        TaskDependency dependency = taskDependencyRepository.findAllByTaskId(taskId)
                .stream()
                .filter(td -> td.getDependsOnTask().getId().equals(dependsOnTaskId))
                .findFirst()
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Dependency not found"
                ));

        boolean wasBlocked = taskDependencyRepository.hasPendingDependencies(taskId);

        taskDependencyRepository.delete(dependency);
        taskDependencyRepository.flush();

        boolean isStillBlocked = taskDependencyRepository.hasPendingDependencies(taskId);

        if (wasBlocked
        && !isStillBlocked
        && task.getStatus() == TaskStatus.TODO
        && task.getAssignee() != null) {
            notificationService.notifyTaskUnblocked(task);
        }
    }

    public Page<TaskDependencyResponse> findDependencies(
            String email,
            Long projectId,
            Long taskId,
            Pageable pageable
    ) {
        Long userId = findUserByEmail(email).getId();

        validateTask(taskId, userId, projectId);

        return taskDependencyRepository.findAllByTaskId(taskId, pageable)
                .map(dependency -> TaskDependencyResponse.from(dependency.getDependsOnTask()));
    }

    public Page<TaskDependencyResponse> findDependents(
            String email,
            Long projectId,
            Long taskId,
            Pageable pageable
    ) {
        Long userId = findUserByEmail(email).getId();

        validateTask(taskId, userId, projectId);

        return taskDependencyRepository.findAllByDependsOnTaskId(taskId, pageable)
                .map(dependency -> TaskDependencyResponse.from(dependency.getTask()));
    }

    public TaskDependencyStatusResponse getDependencyStatus(
            String email,
            Long projectId,
            Long taskId
    ) {
        Long userId = findUserByEmail(email).getId();

        validateTask(taskId, userId, projectId);

        long totalDependencies = taskDependencyRepository.countAllDependencies(taskId);
        long pendingDependencies = taskDependencyRepository.countPendingDependencies(taskId);

        return new TaskDependencyStatusResponse(
                taskId,
                pendingDependencies > 0,
                totalDependencies,
                pendingDependencies
        );
    }

    private User findUserByEmail(String email) {
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.UNAUTHORIZED,
                        "Authenticated user not found"
                ));
    }

    private void validateTask(Long taskId, Long userId, Long projectId) {

        Task task = taskRepository.findByIdAndProjectMemberUserId(taskId, userId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Task not found"
                ));

        if (!task.getProject().getId().equals(projectId)) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Task not found in this project"
            );
        }
    }

    private Task[] validateTasksAndLockProject(
            Long userId,
            Long projectId,
            Long taskId,
            Long dependsOnTaskId
    ) {
        Task task = taskRepository.findByIdAndProjectMemberUserId(taskId, userId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Task not found"
                ));

        Task dependsOnTask = taskRepository.findByIdAndProjectMemberUserId(dependsOnTaskId, userId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Dependency task not found"
                ));

        if (!task.getProject().getId().equals(projectId)) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Task not found in this project"
            );
        }

        if (!task.getProject().getId().equals(dependsOnTask.getProject().getId())) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Tasks must belong to the same project"
            );
        }

        projectRepository.findByIdForUpdate(task.getProject().getId())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Project not found"
                ));

        entityManager.refresh(task);
        entityManager.refresh(dependsOnTask);

        return new Task[]{task, dependsOnTask};
    }
}
