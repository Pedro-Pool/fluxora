package com.fluxora.repository;

import com.fluxora.config.AbstractIntegrationTest;
import com.fluxora.entity.*;
import com.fluxora.enums.*;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class TaskDependencyRepositoryTest extends AbstractIntegrationTest {

    @Autowired
    private TaskDependencyRepository taskDependencyRepository;

    @Autowired
    private EntityManager entityManager;

    private User owner;
    private Project project;

    @BeforeEach
    void setUp() {
        owner = new User(
                "Owner",
                "owner@example.com",
                "$2a$10$abcdefghijklmnopqrstuu123456789012345678901234567890"
        );

        entityManager.persist(owner);

        project = new Project("Owner Project", "Test project");
        project.assignTo(owner);

        entityManager.persist(project);
        entityManager.flush();
    }

    private Task createTask(String title, TaskStatus status) {
        Task task = new Task(title, "Integration test task");
        task.assignTo(project);
        task.setCreatedBy(owner);
        task.updatePlanning(status, TaskPriority.MEDIUM, null, null);

        entityManager.persist(task);
        entityManager.flush();

        return task;
    }

    private TaskDependency createDependency(Task task, Task dependsOnTask) {
        TaskDependency dependency = new TaskDependency(task, dependsOnTask);

        entityManager.persist(dependency);
        entityManager.flush();

        return dependency;
    }

    @Test
    @DisplayName("Should detect direct dependency")
    void test_01() {
        Task taskA = createTask("Task A", TaskStatus.TODO);
        Task taskB = createTask("Task B", TaskStatus.TODO);

        createDependency(taskB, taskA);

        boolean result = taskDependencyRepository.hasTransitiveDependency(
                taskB.getId(),
                taskA.getId()
        );

        assertThat(result).isTrue();
    }

    @Test
    @DisplayName("Should detect transitive dependency through multiple levels")
    void test_02() {
        Task taskA = createTask("Task A", TaskStatus.TODO);
        Task taskB = createTask("Task B", TaskStatus.TODO);
        Task taskC = createTask("Task C", TaskStatus.TODO);
        Task taskD = createTask("Task D", TaskStatus.TODO);

        createDependency(taskB, taskA);
        createDependency(taskC, taskB);
        createDependency(taskD, taskC);

        boolean result = taskDependencyRepository.hasTransitiveDependency(
                taskD.getId(),
                taskA.getId()
        );

        assertThat(result).isTrue();
    }

    @Test
    @DisplayName("Should return false when tasks have no dependency relationship")
    void test_03() {
        Task taskA = createTask("Task A", TaskStatus.TODO);
        Task taskB = createTask("Task B", TaskStatus.TODO);

        boolean result = taskDependencyRepository.hasTransitiveDependency(
                taskA.getId(),
                taskB.getId()
        );

        assertThat(result).isFalse();
    }

    @Test
    @DisplayName("Should detect dependency through multiple paths")
    void test_04() {
        Task taskA = createTask("Task A", TaskStatus.TODO);
        Task taskB = createTask("Task B", TaskStatus.TODO);
        Task taskC = createTask("Task C", TaskStatus.TODO);
        Task taskD = createTask("Task D", TaskStatus.TODO);

        createDependency(taskB, taskA);
        createDependency(taskC, taskA);
        createDependency(taskD, taskB);
        createDependency(taskD, taskC);

        boolean result = taskDependencyRepository.hasTransitiveDependency(
                taskD.getId(),
                taskA.getId()
        );

        assertThat(result).isTrue();
    }

    @Test
    @DisplayName("Should return false when branching paths do not reach target")
    void test_05() {
        Task taskA = createTask("Task A", TaskStatus.TODO);
        Task taskB = createTask("Task B", TaskStatus.TODO);
        Task taskC = createTask("Task C", TaskStatus.TODO);
        Task taskD = createTask("Task D", TaskStatus.TODO);
        Task taskE = createTask("Task E", TaskStatus.TODO);

        createDependency(taskB, taskA);
        createDependency(taskC, taskA);
        createDependency(taskD, taskB);
        createDependency(taskD, taskC);

        boolean result = taskDependencyRepository.hasTransitiveDependency(
                taskD.getId(),
                taskE.getId()
        );

        assertThat(result).isFalse();
    }

    @Test
    @DisplayName("Should detect shared dependencies in a complex graph")
    void test_06() {
        Task taskA = createTask("Task A", TaskStatus.TODO);
        Task taskB = createTask("Task B", TaskStatus.TODO);
        Task taskC = createTask("Task C", TaskStatus.TODO);
        Task taskD = createTask("Task D", TaskStatus.TODO);
        Task taskE = createTask("Task E", TaskStatus.TODO);

        createDependency(taskB, taskA);
        createDependency(taskC, taskA);
        createDependency(taskD, taskB);
        createDependency(taskD, taskC);
        createDependency(taskE, taskD);

        boolean result = taskDependencyRepository.hasTransitiveDependency(
                taskE.getId(),
                taskA.getId()
        );

        assertThat(result).isTrue();
    }
    @Test
    @DisplayName("Should return all dependencies of a task")
    void test_07() {
        Task taskA = createTask("Task A", TaskStatus.TODO);
        Task taskB = createTask("Task B", TaskStatus.TODO);
        Task taskC = createTask("Task C", TaskStatus.TODO);

        createDependency(taskC, taskA);
        createDependency(taskC, taskB);

        List<TaskDependency> result =
                taskDependencyRepository.findAllByTaskId(taskC.getId());

        assertThat(result)
                .hasSize(2)
                .extracting(td -> td.getDependsOnTask().getId())
                .containsExactlyInAnyOrder(taskA.getId(), taskB.getId());
    }

    @Test
    @DisplayName("Should return all tasks that depend on a task")
    void test_08() {
        Task taskA = createTask("Task A", TaskStatus.TODO);
        Task taskB = createTask("Task B", TaskStatus.TODO);
        Task taskC = createTask("Task C", TaskStatus.TODO);

        createDependency(taskB, taskA);
        createDependency(taskC, taskA);

        List<TaskDependency> result =
                taskDependencyRepository.findAllByDependsOnTaskId(taskA.getId());

        assertThat(result)
                .hasSize(2)
                .extracting(td -> td.getTask().getId())
                .containsExactlyInAnyOrder(taskB.getId(), taskC.getId());
    }

    @Test
    @DisplayName("Should return true when dependency exists")
    void test_09() {
        Task taskA = createTask("Task A", TaskStatus.TODO);
        Task taskB = createTask("Task B", TaskStatus.TODO);

        createDependency(taskB, taskA);

        boolean result = taskDependencyRepository.existsByTaskIdAndDependsOnTaskId(
                taskB.getId(),
                taskA.getId()
        );

        assertThat(result).isTrue();
    }

    @Test
    @DisplayName("Should return false when dependency does not exist")
    void test_10() {
        Task taskA = createTask("Task A", TaskStatus.TODO);
        Task taskB = createTask("Task B", TaskStatus.TODO);

        boolean result = taskDependencyRepository.existsByTaskIdAndDependsOnTaskId(
                taskB.getId(),
                taskA.getId()
        );

        assertThat(result).isFalse();
    }

    @Test
    @DisplayName("Should detect pending dependencies")
    void test_11() {
        Task taskA = createTask("Task A", TaskStatus.TODO);
        Task taskB = createTask("Task B", TaskStatus.TODO);

        createDependency(taskB, taskA);

        boolean result =
                taskDependencyRepository.hasPendingDependencies(taskB.getId());

        assertThat(result).isTrue();
    }

    @Test
    @DisplayName("Should not consider completed dependencies as pending")
    void test_12() {
        Task taskA = createTask("Task A", TaskStatus.DONE);
        Task taskB = createTask("Task B", TaskStatus.TODO);

        createDependency(taskB, taskA);

        boolean result =
                taskDependencyRepository.hasPendingDependencies(taskB.getId());

        assertThat(result).isFalse();
    }

    @Test
    @DisplayName("Should detect multiple pending dependencies")
    void test_13() {
        Task taskA = createTask("Task A", TaskStatus.TODO);
        Task taskB = createTask("Task B", TaskStatus.IN_PROGRESS);
        Task taskC = createTask("Task C", TaskStatus.DONE);
        Task taskD = createTask("Task D", TaskStatus.TODO);

        createDependency(taskD, taskA);
        createDependency(taskD, taskB);
        createDependency(taskD, taskC);

        boolean result =
                taskDependencyRepository.hasPendingDependencies(taskD.getId());

        assertThat(result).isTrue();
    }

    @Test
    @DisplayName("Should return false when task has no dependencies")
    void test_14() {
        Task task = createTask("Task without dependencies", TaskStatus.TODO);

        boolean result =
                taskDependencyRepository.hasPendingDependencies(task.getId());

        assertThat(result).isFalse();
    }
}