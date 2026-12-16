package com.fluxora.repository;

import com.fluxora.entity.TaskDependency;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;

public interface TaskDependencyRepository extends JpaRepository<TaskDependency, Long> {

    List<TaskDependency> findAllByTaskId(Long taskId);

    Page<TaskDependency> findAllByTaskId(Long taskId, Pageable pageable);

    List<TaskDependency> findAllByDependsOnTaskId(Long dependsOnTaskId);

    boolean existsByTaskIdAndDependsOnTaskId(Long taskId, Long dependsOnTaskId);

    Page<TaskDependency> findAllByDependsOnTaskId(
            Long dependsOnTaskId,
            Pageable pageable
    );

    @Query("""
            SELECT COUNT(td) > 0
            FROM TaskDependency td
            WHERE td.task.id = :taskId
                AND td.dependsOnTask.status <> com.fluxora.enums.TaskStatus.DONE
            """)
    boolean hasPendingDependencies(@Param("taskId") Long taskId);

    @Query(value = """
            WITH RECURSIVE dependency_chain AS (
                SELECT td.depends_on_task_id
                FROM task_dependencies td
                WHERE td.task_id = :taskId
    
                UNION
    
                SELECT td.depends_on_task_id
                FROM task_dependencies td
                INNER JOIN dependency_chain dc
                    ON td.task_id = dc.depends_on_task_id
            )
            SELECT EXISTS (
                SELECT 1
                FROM dependency_chain
                WHERE depends_on_task_id = :targetTaskId
            )
            """, nativeQuery = true)
    boolean hasTransitiveDependency(
            @Param("taskId") Long taskId,
            @Param("targetTaskId") Long targetTaskId
    );

    @Query("""
            SELECT DISTINCT td.task.id
            FROM TaskDependency td
            WHERE td.dependsOnTask.id IN :taskIds
            """)
    List<Long> findDependentTaskIdsByDependsOnTaskIds(@Param("taskIds")Collection<Long> taskIds);

    @Query("""
            SELECT COUNT(td)
            FROM TaskDependency td
            WHERE td.task.id = :taskId
            """)
    long countAllDependencies(@Param("taskId") Long taskId);

    @Query("""
            SELECT COUNT(td)
            FROM TaskDependency td
            WHERE td.task.id = :taskId
                AND td.dependsOnTask.status <> com.fluxora.enums.TaskStatus.DONE
            """)
    long countPendingDependencies(@Param("taskId") Long taskId);
}
