package com.fluxora.service;


import com.fluxora.dto.request.TaskReminderRequest;
import com.fluxora.dto.response.TaskReminderConfigurationResponse;
import com.fluxora.dto.response.TaskReminderResponse;
import com.fluxora.entity.RecurrenceSeries;
import com.fluxora.entity.Task;
import com.fluxora.entity.TaskReminder;
import com.fluxora.entity.User;
import com.fluxora.enums.TaskReminderStatus;
import com.fluxora.enums.TaskReminderType;
import com.fluxora.enums.TaskStatus;
import com.fluxora.repository.TaskReminderRepository;
import com.fluxora.repository.TaskRepository;
import com.fluxora.repository.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.*;

@Service
public class TaskReminderService {

    private static final LocalTime DEFAULT_DUE_TIME = LocalTime.of(9, 0);

    private final TaskReminderRepository taskReminderRepository;
    private final TaskRepository taskRepository;
    private final UserRepository userRepository;

    public TaskReminderService(
            TaskReminderRepository taskReminderRepository,
            TaskRepository taskRepository,
            UserRepository userRepository) {
        this.taskReminderRepository = taskReminderRepository;
        this.taskRepository = taskRepository;
        this.userRepository = userRepository;
    }

    @Transactional
    public TaskReminderConfigurationResponse configure(
            Long taskId,
            TaskReminderRequest request,
            String email
    ) {
        User user = findUser(email);
        Task task = findByTask(taskId);

        validateAssignee(task, user);

        if (request == null || request.reminderTypes() == null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Reminder types are required"
            );
        }

        validateTaskStatus(task);

        if (task.getDueDate() == null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "A due date is required to configure reminders"
            );
        }

            Set<TaskReminderType> reminderTypes = new HashSet<>(request.reminderTypes());

            Instant now = Instant.now();

            List<Task> affectedTasks = findAffectedTasks(task);

            if (task.getRecurrenceSeries() != null) {
                task.getRecurrenceSeries().updateReminderTypes(reminderTypes);
            }

            List<TaskReminderType> unavailableTypes = new ArrayList<>();

            for (Task affectedTask : affectedTasks) {
                List<TaskReminderType> unavailable =
                        synchronizeReminders(affectedTask, reminderTypes, now);

                if (affectedTask.getId().equals(task.getId())) {
                    unavailableTypes.addAll(unavailable);
                }
            }

            return buildConfigurationResponse(task, unavailableTypes);
    }

    @Transactional(readOnly = true)
    public TaskReminderConfigurationResponse findByTask(Long taskId, String email) {
        User user = findUser(email);
        Task task = findByTask(taskId);

        validateAssignee(task, user);

        return buildConfigurationResponse(task, List.of());
    }

    @Transactional
    public void inheritSeriesReminders(Task task) {
        if (task == null || task.getRecurrenceSeries() == null) {
            return;
        }

        if (task.getDueDate() == null) {
            return;
        }

        Set<TaskReminderType> reminderTypes = new HashSet<>(task.getRecurrenceSeries().getReminderTypes());

        if (reminderTypes.isEmpty()) {
            return;
        }

        synchronizeReminders(task, reminderTypes, Instant.now());
    }

    private List<TaskReminderType> synchronizeReminders(
            Task task,
            Set<TaskReminderType> requestedTypes,
            Instant now
    ) {
        List<TaskReminder> existingReminders =
                taskReminderRepository.findByTaskId(task.getId());

        List<TaskReminderType> unavailableTypes = new ArrayList<>();

        for (TaskReminder reminder : existingReminders) {
            if (reminder.getStatus() != TaskReminderStatus.PENDING) {
                continue;
            }

            if (!requestedTypes.contains(reminder.getReminderType())) {
                reminder.cancel();
                continue;
            }

            Instant sendAt = calculateSendAt(task, reminder.getReminderType());

            reminder.updatedRecipient(task.getAssignee());
            reminder.reschedule(sendAt);

            if (!sendAt.isAfter(now)) {
                reminder.cancel();

                unavailableTypes.add(reminder.getReminderType());
            }
        }

        for (TaskReminderType reminderType : requestedTypes) {
            if (unavailableTypes.contains(reminderType)) {
                continue;
            }

            boolean alreadyExists = existingReminders.stream()
                    .anyMatch(reminder -> reminder.getReminderType() == reminderType
                    && reminder.getStatus() != TaskReminderStatus.CANCELED);

            if (alreadyExists) {
                continue;
            }

            Instant sendAt = calculateSendAt(task, reminderType);

            TaskReminder reminder = new TaskReminder(
                    task,
                    task.getAssignee(),
                    reminderType,
                    sendAt
            );

            if (!sendAt.isAfter(now)) {
                reminder.cancel();
                unavailableTypes.add(reminderType);
            }

            taskReminderRepository.save(reminder);
        }

        return unavailableTypes;
    }

    @Transactional
    public void reschedulePendingReminders(Task task) {
        List<TaskReminder> reminders = taskReminderRepository
                .findByTaskIdAndStatus(task.getId(), TaskReminderStatus.PENDING);

        if (task.getDueDate() == null) {
            reminders.forEach(TaskReminder::cancel);
            return;
        }

        Instant now  = Instant.now();

        for (TaskReminder reminder : reminders) {
            Instant sendAt = calculateSendAt(task, reminder.getReminderType());

            reminder.reschedule(sendAt);

            if (!sendAt.isAfter(now)) {
                reminder.cancel();
            }
        }
    }

    @Transactional
    public void updatePendingRecipients(Task task) {
        List<TaskReminder> reminders = taskReminderRepository
                .findByTaskIdAndStatus(task.getId(), TaskReminderStatus.PENDING);

        for (TaskReminder reminder : reminders) {
            reminder.updatedRecipient(task.getAssignee());
        }
    }

    public void cancelPendingReminders(Task task) {
        taskReminderRepository.findByTaskIdAndStatus(task.getId(), TaskReminderStatus.PENDING)
                .forEach(TaskReminder::cancel);
    }

    private Instant calculateSendAt(Task task, TaskReminderType reminderType) {
        LocalDate dueDate = task.getDueDate();

        LocalTime dueTime = task.getDueTime() != null
                ? task.getDueTime() : DEFAULT_DUE_TIME;

        String timezone = task.getRecurrenceSeries() != null
                ? task.getRecurrenceSeries().getTimezone() : task.getTimezone();

        ZoneId zoneId = ZoneId.of(timezone);

        Instant dueAt = dueDate.atTime(dueTime).atZone(zoneId).toInstant();

        return switch (reminderType) {
            case AT_DUE_TIME -> dueAt;
            case FIFTEEN_MINUTES -> dueAt.minusSeconds(15 * 60L);
            case THIRTY_MINUTES -> dueAt.minusSeconds(30 * 60L);
            case ONE_HOUR -> dueAt.minusSeconds(60 * 60L);
            case TWO_HOURS -> dueAt.minusSeconds(2 * 60 * 60L);
            case ONE_DAY -> dueAt.minusSeconds(24 * 60 * 60L);
            case TWO_DAYS -> dueAt.minusSeconds(2 * 24 * 60 * 60L);
            case ONE_WEEK -> dueAt.minusSeconds(7 * 24 * 60 * 60L);
        };
    }

    private List<Task> findAffectedTasks(Task task) {
        RecurrenceSeries series = task.getRecurrenceSeries();

        if (series == null) {
            return List.of(task);
        }

        return taskRepository
                .findPendingOccurrencesByRecurrenceSeriesId(series.getId())
                .stream()
                .filter(occurrence ->
                        occurrence.getRecurrenceSequence() >= task.getRecurrenceSequence()
                )
                .sorted(Comparator.comparing(Task::getRecurrenceSequence))
                .toList();
    }

    private TaskReminderConfigurationResponse buildConfigurationResponse(
            Task task,
            List<TaskReminderType> unavailableTypes) {
        List<TaskReminderResponse> reminders =
                taskReminderRepository.findByTaskId(task.getId())
                        .stream()
                        .filter(reminder ->
                                reminder.getStatus() != TaskReminderStatus.CANCELED)
                        .sorted(Comparator.comparing(TaskReminder::getSendAt))
                        .map(this::toResponse)
                        .toList();

        return new TaskReminderConfigurationResponse(reminders, unavailableTypes.stream().distinct().toList());
    }

    private TaskReminderResponse toResponse(TaskReminder reminder) {
        return new TaskReminderResponse(
                reminder.getId(),
                reminder.getReminderType(),
                reminder.getSendAt(),
                reminder.getStatus(),
                reminder.getCreatedAt(),
                reminder.getSentAt()
        );
    }

    private User findUser(String email) {
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));
    }

    private Task findByTask(Long taskId) {
        return taskRepository.findById(taskId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Task not found"));
    }

    private void validateAssignee(Task task, User user) {
        if (task.getAssignee() == null
        || !task.getAssignee().getId().equals(user.getId())) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Only the current assignee can manage task reminders"
                    );
        }
    }

    private void validateTaskStatus(Task task) {
        if (task.getStatus() != TaskStatus.TODO
        && task.getStatus() != TaskStatus.IN_PROGRESS) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Reminders can only be configured for active tasks"
            );
        }
    }
}
