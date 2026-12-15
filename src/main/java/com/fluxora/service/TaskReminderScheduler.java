package com.fluxora.service;

import com.fluxora.entity.TaskReminder;
import com.fluxora.enums.TaskReminderStatus;
import com.fluxora.repository.TaskReminderRepository;
import org.slf4j.LoggerFactory;
import org.slf4j.Logger;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.List;


@Component
public class TaskReminderScheduler {

    private static final Logger logger = LoggerFactory.getLogger(TaskReminderScheduler.class);

    private final TaskReminderRepository taskReminderRepository;
    private final TaskReminderProcessingService taskReminderProcessingService;

    public TaskReminderScheduler(
            TaskReminderRepository taskReminderRepository,
            TaskReminderProcessingService taskReminderProcessingService) {
        this.taskReminderRepository = taskReminderRepository;
        this.taskReminderProcessingService = taskReminderProcessingService;
    }

    @Scheduled(cron = "${fluxora.reminders.scheduler-cron:0 * * * * *}")
    public void processDueReminders() {
        Instant now = Instant.now();

        List<TaskReminder> reminders = taskReminderRepository.findDueReminders(
                TaskReminderStatus.PENDING, now
        );

        for (TaskReminder reminder : reminders) {
            try {
                taskReminderProcessingService.processReminder(reminder.getId());
            } catch (Exception exception) {
                logger.error(
                        "Failed to process task reminder with ID: {}",
                        reminder.getId(), exception
                );
            }
        }
    }
}
