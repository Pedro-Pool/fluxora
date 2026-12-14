package com.fluxora.entity;

import com.fluxora.enums.TaskReminderStatus;
import com.fluxora.enums.TaskReminderType;
import jakarta.persistence.*;
import com.fluxora.enums.converter.TaskReminderTypeConverter;

import java.time.Instant;
import java.util.Objects;

@Entity
@Table(name = "task_reminders")
public class TaskReminder {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "task_id", nullable = false)
    private Task task;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Convert(converter = TaskReminderTypeConverter.class)
    @Column(name = "reminder_type", nullable = false, length = 30)
    private TaskReminderType reminderType;

    @Column(name = "send_at", nullable = false)
    private Instant sendAt;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private TaskReminderStatus status = TaskReminderStatus.PENDING;

    @Column(name = "created_at", updatable = false)
    private Instant createdAt;

    @Column(name = "sent_at")
    private Instant sentAt;

    protected TaskReminder(){}

    public TaskReminder(Task task, User user, TaskReminderType reminderType, Instant sendAt) {
        this.task = Objects.requireNonNull(task);
        this.user = Objects.requireNonNull(user);
        this.reminderType = Objects.requireNonNull(reminderType);
        this.sendAt = Objects.requireNonNull(sendAt);
        this.status = TaskReminderStatus.PENDING;
        this.createdAt = Instant.now();
    }

    public void updatedRecipient(User user) {
        if (status != TaskReminderStatus.PENDING) {
            throw new IllegalStateException("Only pending reminders can change recipient");
        }

        this.user = Objects.requireNonNull(user);
    }

    public void reschedule(Instant sendAt) {
        if (status != TaskReminderStatus.PENDING) {
            throw new IllegalStateException("Only pending reminders can change recipient");
        }

        this.sendAt = Objects.requireNonNull(sendAt);
    }

    public void markAsSent(Instant sentAt) {
        if (status != TaskReminderStatus.PENDING) {
            throw new IllegalStateException("Only pending reminders can be marked as sent");
        }

        this.status = TaskReminderStatus.SENT;
        this.sentAt = Objects.requireNonNull(sentAt);
    }

    public void cancel() {
        if (status == TaskReminderStatus.PENDING) {
            this.status = TaskReminderStatus.CANCELED;
        }
    }

    public Long getId() {
        return id;
    }

    public Task getTask() {
        return task;
    }

    public User getUser() {
        return user;
    }

    public TaskReminderType getReminderType() {
        return reminderType;
    }

    public Instant getSendAt() {
        return sendAt;
    }

    public TaskReminderStatus getStatus() {
        return status;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getSentAt() {
        return sentAt;
    }
}
