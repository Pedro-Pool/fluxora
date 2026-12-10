package com.fluxora.service;


import com.fluxora.dto.request.SubtaskRequest;
import com.fluxora.dto.response.SubtaskResponse;
import com.fluxora.dto.request.SubtaskUpdateRequest;
import com.fluxora.entity.Task;
import com.fluxora.entity.TaskHistory;
import com.fluxora.entity.User;
import com.fluxora.enums.TaskHistoryAction;
import com.fluxora.enums.TaskPriority;
import com.fluxora.enums.TaskStatus;
import com.fluxora.exception.TaskNotFoundException;
import com.fluxora.mapper.SubtaskMapper;
import com.fluxora.repository.ProjectMemberRepository;
import com.fluxora.repository.TaskHistoryRepository;
import com.fluxora.repository.TaskRepository;
import com.fluxora.repository.UserRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.util.List;
import java.util.Objects;

@Service
@Transactional(readOnly = true)
public class SubtaskService {

    private final TaskRepository taskRepository;
    private final UserRepository userRepository;
    private final TaskHistoryRepository taskHistoryRepository;
    private final ProjectMemberRepository projectMemberRepository;

    public SubtaskService(TaskRepository taskRepository,
                          UserRepository userRepository,
                          TaskHistoryRepository taskHistoryRepository,
                          ProjectMemberRepository projectMemberRepository) {
        this.taskRepository = taskRepository;
        this.userRepository = userRepository;
        this.taskHistoryRepository = taskHistoryRepository;
        this.projectMemberRepository = projectMemberRepository;
    }

    @Transactional
    public SubtaskResponse create(
            Long parentTaskId,
            SubtaskRequest request,
            String email
    ){
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.UNAUTHORIZED, "Authenticated user not found"
                ));

        Task parentTask = taskRepository.findByIdAndProjectMemberUserId(parentTaskId, user.getId())
                .orElseThrow(() -> new TaskNotFoundException(parentTaskId));

        if (parentTask.getParentTask() != null){
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "A subtask cannot have subtasks"
            );
        }

        Task subtask = new Task(
                request.title(), request.description()
        );

        subtask.assignTo(parentTask.getProject());
        subtask.setCreatedBy(user);
        subtask.assignTo(parentTask.getAssignee());

        parentTask.addSubtask(subtask);

        TaskStatus oldParentStatus = parentTask.getStatus();

        if (oldParentStatus == TaskStatus.DONE){
            parentTask.reopen();

            taskHistoryRepository.save(new TaskHistory(
                    parentTask.getProject(),
                    parentTask,
                    user,
                    TaskHistoryAction.REOPENED,
                    "status",
                    oldParentStatus.name(),
                    parentTask.getStatus().name()
            ));
        }

        Task savedSubtask = taskRepository.save(subtask);

        taskHistoryRepository.save(new TaskHistory(
                savedSubtask.getProject(),
                savedSubtask,
                user,
                TaskHistoryAction.CREATED,
                null,
                null,
                null
        ));

        return SubtaskMapper.toResponse(savedSubtask);
    }

    public Page<SubtaskResponse> findAll(Long parentTaskId, String email, Pageable pageable){
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.UNAUTHORIZED, "Authenticated user not found"
                ));

        Task parentTask = taskRepository.findByIdAndProjectMemberUserId(parentTaskId, user.getId())
                .orElseThrow(() -> new TaskNotFoundException(parentTaskId));

        if (parentTask.getParentTask() != null){
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "A subtask cannot have subtasks"
            );
        }

        return taskRepository.findAllByParentTaskId(parentTaskId, pageable)
                .map(SubtaskMapper::toResponse);
    }

    @Transactional
    public SubtaskResponse update(
            Long parentTaskId,
            Long subtaskId,
            SubtaskUpdateRequest request,
            String email
    ) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.UNAUTHORIZED, "Authenticated user not found"
                ));

        Task parentTask = taskRepository.findByIdAndProjectMemberUserId(parentTaskId, user.getId())
                .orElseThrow(() -> new TaskNotFoundException(parentTaskId));

        if (parentTask.getParentTask() != null){
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "A subtask cannot have subtasks"
            );
        }

        Task subtask = taskRepository.findByIdAndProjectMemberUserId(subtaskId, user.getId())
                .orElseThrow(() -> new TaskNotFoundException(subtaskId));

        if (subtask.getParentTask() == null
        || !Objects.equals(subtask.getParentTask().getId(), parentTaskId)){
            throw new TaskNotFoundException(subtaskId);
        }

        User assignee = findAssigneeForProject(request.assigneeId(), parentTask.getProject().getId());

        String oldTitle = subtask.getTitle();
        String oldDescription = subtask.getDescription();
        TaskStatus oldStatus = subtask.getStatus();
        TaskPriority oldPriority = subtask.getPriority();
        LocalDate oldDueDate = subtask.getDueDate();

        Long oldAssigneeId = subtask.getAssignee() != null
                ? subtask.getAssignee().getId() : null;

        subtask.assignTo(assignee);
        subtask.updateDetails(request.title(), request.description());

        if (!Objects.equals(oldTitle, subtask.getTitle())){
            taskHistoryRepository.save(new TaskHistory(
                    subtask.getProject(),
                    subtask,
                    user,
                    TaskHistoryAction.UPDATED,
                    "title",
                    oldTitle,
                    subtask.getTitle()
            ));
        }

        if (!Objects.equals(oldDescription, subtask.getDescription())){
            taskHistoryRepository.save(new TaskHistory(
                    subtask.getProject(),
                    subtask,
                    user,
                    TaskHistoryAction.UPDATED,
                    "description",
                    oldDescription,
                    subtask.getDescription()
            ));
        }

        subtask.updatePlanning(request.status(), request.priority(), request.dueDate(), null);

        if (request.status() == TaskStatus.DONE) {
            subtask.completed();
        } else if (request.status() == TaskStatus.CANCELED) {
            subtask.cancel();
        } else if (request.status() == TaskStatus.TODO
                || request.status() == TaskStatus.IN_PROGRESS) {
            subtask.reopen();

            if (request.status() == TaskStatus.IN_PROGRESS) {
                subtask.updatePlanning(
                        request.status(), request.priority(), request.dueDate(), null
                );
            }
        }

        TaskStatus newStatus = subtask.getStatus();

        if (!Objects.equals(oldStatus, newStatus)) {
            TaskHistoryAction action;

            if (newStatus == TaskStatus.DONE) {
                action = TaskHistoryAction.COMPLETED;
            } else if (newStatus == TaskStatus.CANCELED) {
                action = TaskHistoryAction.CANCELED;
            } else {
                action = TaskHistoryAction.REOPENED;
            }

            taskHistoryRepository.save(new TaskHistory(
                    subtask.getProject(),
                    subtask,
                    user,
                    action,
                    "status",
                    oldStatus != null ? oldStatus.name() : null,
                    newStatus != null ? newStatus.name() : null
            ));
        }

        if (!Objects.equals(oldPriority, subtask.getPriority())){
            taskHistoryRepository.save(new TaskHistory(
                    subtask.getProject(),
                    subtask,
                    user,
                    TaskHistoryAction.UPDATED,
                    "priority",
                    oldPriority != null ? oldPriority.name() : null,
                    subtask.getPriority() != null ? subtask.getPriority().name() : null
            ));
        }

        if (!Objects.equals(oldDueDate, subtask.getDueDate())) {
            taskHistoryRepository.save(new TaskHistory(
                    subtask.getProject(),
                    subtask,
                    user,
                    TaskHistoryAction.UPDATED,
                    "dueDate",
                    oldDueDate != null ? oldDueDate.toString() : null,
                    subtask.getDueDate() != null ? subtask.getDueDate().toString() : null
            ));
        }

        Long newAssigneeId = subtask.getAssignee() != null
                ? subtask.getAssignee().getId() :null;

        if (!Objects.equals(oldAssigneeId, newAssigneeId)) {
            taskHistoryRepository.save(new TaskHistory(
                    subtask.getProject(),
                    subtask,
                    user,
                    TaskHistoryAction.ASSIGNED,
                    "assignee",
                    oldAssigneeId != null ? oldAssigneeId.toString() : null,
                    newAssigneeId != null ? newAssigneeId.toString() : null
            ));
        }

        synchronizeParentStatus(parentTask, user);

        return SubtaskMapper.toResponse(subtask);
    }

    private void synchronizeParentStatus(Task parentTask, User user){
        boolean hasPendingSubtasks = taskRepository.existsByParentTaskIdAndStatusNotIn(
                parentTask.getId(), List.of(TaskStatus.DONE, TaskStatus.CANCELED));

        TaskStatus oldStatus = parentTask.getStatus();

        if (oldStatus == TaskStatus.CANCELED){
            return;
        }

        if (!hasPendingSubtasks && oldStatus != TaskStatus.DONE){
            parentTask.completed();
        } else if (hasPendingSubtasks && oldStatus == TaskStatus.DONE) {
            parentTask.reopen();
        }

        TaskStatus newStatus = parentTask.getStatus();

        if (!Objects.equals(oldStatus, newStatus)){
            TaskHistoryAction action = newStatus == TaskStatus.DONE
                    ? TaskHistoryAction.COMPLETED
                    : TaskHistoryAction.REOPENED;

            taskHistoryRepository.save(new TaskHistory(
                    parentTask.getProject(),
                    parentTask,
                    user,
                    action,
                    "status",
                    oldStatus.name(),
                    newStatus.name()
            ));
        }
    }

    private User findAssigneeForProject(Long assigneeId, Long projectId) {
        if (assigneeId == null){
            return null;
        }

        User assignee = userRepository.findById(assigneeId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Assignee not found"
                ));

        if (!projectMemberRepository.existsByProjectIdAndUserId(projectId, assigneeId)){
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Assignee must be a member of the project"
            );
        }

        return assignee;
    }
}
