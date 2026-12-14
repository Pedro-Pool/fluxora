package com.fluxora.repository;

import com.fluxora.entity.TaskReminder;
import com.fluxora.enums.TaskReminderStatus;
import com.fluxora.enums.TaskReminderType;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface TaskReminderRepository extends JpaRepository<TaskReminder, Long> {

    List<TaskReminder>  findByTaskId(Long taskId);

    List<TaskReminder> findByTaskIdAndStatus(Long taskId, TaskReminderStatus status);

    Optional<TaskReminder> findByTaskIdAndReminderType(Long taskId, TaskReminderType reminderType);

    Optional<TaskReminder> findByTaskIdAndReminderTypeAndStatusNot(
            Long taskId,
            TaskReminderType reminderType,
            TaskReminderStatus status
    );

    boolean existsByTaskIdAndReminderType(Long taskId, TaskReminderType reminderType);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT reminder
            FROM TaskReminder reminder
            WHERE reminder.id = :id
            """)
    Optional<TaskReminder> findByIdForUpdate(@Param("id") Long id);

    @Query("""
            SELECT reminder
            FROM TaskReminder reminder
            WHERE reminder.status = :status
                AND reminder.sendAt <= :now
            ORDER BY reminder.sendAt ASC, reminder.id ASC
            """)
    List<TaskReminder> findDueReminders(
            @Param("status") TaskReminderStatus status,
            @Param("now") Instant now
            );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT reminder
            FROM TaskReminder reminder
            WHERE reminder.status = 'PENDING'
                AND reminder.sendAt <= :now
            ORDER BY reminder.sendAt ASC, reminder.id ASC
            """)
    List<TaskReminder> findDueRemindersForUpdate(
            @Param("now") Instant now
    );
}
