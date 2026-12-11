package com.fluxora.repository;

import com.fluxora.dto.response.TaskStatisticsResponse;
import com.fluxora.entity.Task;
import com.fluxora.enums.TaskPriority;
import com.fluxora.enums.TaskStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface TaskRepository extends JpaRepository<Task, Long>{

    List<Task> findAllByProjectId(Long projectId);

    Page<Task> findAllByParentTaskId(Long parentTaskId, Pageable pageable);

    boolean existsByParentTaskIdAndStatusNotIn(Long parentTaskId, Collection<TaskStatus> statuses);

    @Query("""
            SELECT new com.fluxora.dto.response.TaskStatisticsResponse(
                COUNT(t),
                COUNT(CASE WHEN t.status = com.fluxora.enums.TaskStatus.TODO THEN 1 ELSE NULL END),
                COUNT(CASE WHEN t.status = com.fluxora.enums.TaskStatus.IN_PROGRESS THEN 1 ELSE NULL END),
                COUNT(CASE WHEN t.status = com.fluxora.enums.TaskStatus.DONE THEN 1 ELSE NULL END),
                COUNT(CASE WHEN t.status = com.fluxora.enums.TaskStatus.CANCELED THEN 1 ELSE NULL END),
                COUNT(CASE WHEN t.dueDate < CURRENT_DATE AND t.status NOT IN(
                            com.fluxora.enums.TaskStatus.DONE,
                            com.fluxora.enums.TaskStatus.CANCELED
                            )
                            THEN 1
                            ELSE NULL
                        END)
                    )
                FROM Task t
                WHERE EXISTS (
                    SELECT pm.id
                    FROM ProjectMember pm
                    WHERE pm.project.id = t.project.id
                      AND pm.user.id = :userId
                )
            """)
    TaskStatisticsResponse findTaskStatistics(
            @Param("userId") Long userId
    );

    @Query("""
            SELECT t
            FROM Task t
            WHERE t.id = :taskId
                AND EXISTS (
                    SELECT pm.id
                    FROM ProjectMember pm
                    WHERE pm.project.id = t.project.id
                        AND pm.user.id = :userId
                )
            """)
    Optional<Task> findByIdAndProjectMemberUserId(
            @Param("taskId") Long taskId,
            @Param("userId") Long userId
    );

    @Query(value = """
            SELECT t
            FROM Task t
            WHERE EXISTS (
              SELECT pm.id
              FROM ProjectMember pm
              WHERE pm.project.id = t.project.id
                  AND pm.user.id = :userId
            )""",
            countQuery = """
            SELECT COUNT(t)
            FROM Task t
            WHERE EXISTS (
                SELECT pm.id
                FROM ProjectMember pm
                WHERE pm.project.id = t.project.id
                    AND pm.user.id = :userId
            )
""")
    Page<Task> findAllByProjectMemberUserId(
            @Param("userId") Long userId,
            Pageable pageable
    );

    @Query("""
        SELECT t
        FROM Task t
        WHERE EXISTS (
            SELECT pm.id
            FROM ProjectMember pm
            WHERE pm.project.id = t.project.id
              AND pm.user.id = :userId
        )
        """)
    List<Task> findAllTasksByProjectMemberUserId(
            @Param("userId") Long userId
    );

    @Query(value = """
            SELECT t
            FROM Task t
            WHERE t.project.id = :projectId
                AND EXISTS (
                SELECT pm.id
                FROM ProjectMember pm
                WHERE pm.project.id = t.project.id
                    AND pm.user.id = :userId
                )
                AND (:status IS NULL OR t.status = :status)
                AND (:priority IS NULL OR t.priority = :priority)
                AND (CAST(:dueDateFrom AS date) IS NULL OR t.dueDate >= :dueDateFrom)
                AND (CAST(:dueDateTo AS date) IS NULL OR t.dueDate <= :dueDateTo)
                AND (:categoryId IS NULL OR EXISTS (
                    SELECT c.id
                    FROM Task taskWithCategory
                    JOIN taskWithCategory.categories c
                    WHERE taskWithCategory.id = t.id
                        AND c.id = :categoryId
                        AND c.user.id = :userId
                ))
            """,
    countQuery = """
            SELECT COUNT(t)
            FROM Task t
            WHERE t.project.id = :projectId
                AND EXISTS (
                SELECT pm.id
                FROM ProjectMember pm
                WHERE pm.project.id = t.project.id
                    AND pm.user.id = :userId
                )
                AND (:status IS NULL OR t.status = :status)
                AND (:priority IS NULL OR t.priority = :priority)
                AND (CAST(:dueDateFrom AS date) IS NULL OR t.dueDate >= :dueDateFrom)
                AND (CAST(:dueDateTo AS date) IS NULL OR t.dueDate <= :dueDateTo)
                AND (:categoryId IS NULL OR EXISTS (
                    SELECT c.id
                    FROM Task taskWithCategory
                    JOIN taskWithCategory.categories c
                    WHERE taskWithCategory.id = t.id
                        AND c.id = :categoryId
                        AND c.user.id = :userId
                ))
            """)
    Page<Task> findAllWithFiltersByProjectMember(
            @Param("projectId") Long projectId,
            @Param("userId") Long userId,
            @Param("status") TaskStatus status,
            @Param("priority") TaskPriority priority,
            @Param("dueDateFrom")LocalDate dueDateFrom,
            @Param("dueDateTo") LocalDate dueDateTo,
            @Param("categoryId") Long categoryId,
            Pageable pageable
    );

    @Query("""
           SELECT t
           FROM Task t
           WHERE t.dueDate < :dueDate
                AND t.status NOT IN :statuses
                AND EXISTS (
                    SELECT pm.id
                    FROM ProjectMember pm
                    WHERE pm.project.id = t.project.id
                        AND pm.user.id = :userId
                )
           """)
    Page<Task> findOverdueTasksByProjectMember(
            @Param("userId") Long userId,
            @Param("dueDate") LocalDate dueDate,
            @Param("statuses") Collection<TaskStatus> statuses,
            Pageable pageable
    );

    @Query("""
           SELECT t
           FROM Task t
           WHERE t.dueDate = :dueDate
                AND t.status NOT IN :statuses
                AND EXISTS (
                    SELECT pm.id
                    FROM ProjectMember pm
                    WHERE pm.project.id = t.project.id
                        AND pm.user.id = :userId
                )
           """)
    Page<Task> findTasksDueTodayByProjectMember(
            @Param("userId") Long userId,
            @Param("dueDate") LocalDate dueDate,
            @Param("statuses") Collection<TaskStatus> statuses,
            Pageable pageable
    );

    @Query("""
           SELECT t
           FROM Task t
           WHERE t.dueDate BETWEEN :startDate AND :endDate
                AND t.status NOT IN :statuses
                AND EXISTS (
                    SELECT pm.id
                    FROM ProjectMember pm
                    WHERE pm.project.id = t.project.id
                        AND pm.user.id = :userId
                )
           """)
    Page<Task> findUpcomingTasksByProjectMember(
            @Param("userId") Long userId,
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate,
            @Param("statuses") Collection<TaskStatus> statuses,
            Pageable pageable
    );

    @Query("""
            SELECT t
            FROM Task t
            LEFT JOIN FETCH t.subtasks
            WHERE t.id = :taskId
            """)
    Optional<Task> findByIdWithSubtasks(
            @Param("taskId") Long taskId
    );

    @Query("""
            SELECT t
            FROM Task t
            WHERE t.recurrenceSeries.id = :seriesId
                AND t.recurrenceSequence = :sequence
            """)
    Optional<Task> findByRecurrenceSeriesIdAndSequence(
            @Param("seriesId") Long seriesId,
            @Param("sequence") Integer sequence
    );

    @Query("""
            SELECT t
            FROM Task t
            WHERE t.recurrenceSeries.id = :seriesId
                AND t.status NOT IN (
                com.fluxora.enums.TaskStatus.DONE,
                com.fluxora.enums.TaskStatus.CANCELED
                )
            ORDER BY t.dueDate ASC, t.recurrenceSequence ASC
            """)
    List<Task> findPendingOccurrencesByRecurrenceSeriesId(
            @Param("seriesId") Long seriesId
    );
}
