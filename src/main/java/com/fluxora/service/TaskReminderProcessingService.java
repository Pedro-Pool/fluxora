package com.fluxora.service;

import com.fluxora.entity.Notification;
import com.fluxora.entity.Task;
import com.fluxora.entity.TaskReminder;
import com.fluxora.entity.User;
import com.fluxora.enums.TaskReminderStatus;
import com.fluxora.repository.NotificationRepository;
import com.fluxora.repository.TaskReminderRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

@Service
public class TaskReminderProcessingService {

    private final TaskReminderRepository taskReminderRepository;
    private final NotificationRepository notificationRepository;

    public TaskReminderProcessingService(
            TaskReminderRepository taskReminderRepository,
            NotificationRepository notificationRepository) {
        this.taskReminderRepository = taskReminderRepository;
        this.notificationRepository = notificationRepository;
    }

    @Transactional
    public void processReminder(Long reminderId) {
        TaskReminder reminder = taskReminderRepository.findByIdForUpdate(reminderId)
                .orElse(null);

        if (reminder == null) {
            return;
        }

        Instant now = Instant.now();

        if (reminder.getStatus() != TaskReminderStatus.PENDING) {
            return;
        }

        if (reminder.getSendAt().isAfter(now)) {
            return;
        }

        User user = reminder.getUser();
        Task task = reminder.getTask();

        if (!notificationRepository.existsByReminderIdAndUserId(reminderId, user.getId())) {
            Notification notification = new Notification(
                    reminder,
                    user,
                    task.getId(),
                    "Task reminder",
                    "Your task \"" + task.getTitle() + "\" is due"
            );

            notificationRepository.save(notification);
        }

        reminder.markAsSent(now);

        taskReminderRepository.save(reminder);
    }
}
