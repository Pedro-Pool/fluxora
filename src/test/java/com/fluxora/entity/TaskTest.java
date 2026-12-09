package com.fluxora.entity;

import com.fluxora.enums.RecurrenceEndType;
import com.fluxora.enums.RecurrenceFrequency;
import com.fluxora.enums.TaskPriority;
import com.fluxora.enums.TaskStatus;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class TaskTest {

    private Project createProject() {
        return new Project("Fluxora Project", "Project description");
    }

    private RecurrenceSeries createRecurrenceSeries(Project project) {
        User creator = new User("John", "john@email.com", "password");

        return new RecurrenceSeries(
                project,
                creator,
                RecurrenceFrequency.DAILY,
                1,
                LocalDate.now(),
                LocalTime.of(9, 0),
                "America/Sao_Paulo",
                RecurrenceEndType.NEVER,
                null,
                null,
                Set.of()
        );
    }

    @Test
    @DisplayName("Should create a task with a valid title")
    void test_01(){
        Task task = new Task(
                "Study Java",
                "Practice unit testing"
        );
        assertEquals("Study Java", task.getTitle());
        assertEquals("Practice unit testing", task.getDescription());
        assertFalse(task.isCompleted());
        assertNull(task.getId());
    }
    @Test
    @DisplayName("Should reject blank title")
    void test_02(){
        assertThrows(IllegalArgumentException.class, () -> new Task("   ", "description"));
    }
    @Test
    @DisplayName("Should complete task")
    void test_03(){
        Task task = new Task("Study java", null);

        task.completed();

        assertTrue(task.isCompleted());
    }
    @Test
    @DisplayName("Should reopen task")
    void test_04(){
        Task task = new Task("Study java", null);
        task.completed();

        task.reopen();

        assertFalse(task.isCompleted());
    }
    @Test
    @DisplayName("Completing task must set status and completed")
    void test_05(){
        Task task = new Task("Study java", "Practice test");

        task.completed();

        assertEquals(TaskStatus.DONE, task.getStatus());
        assertNotNull(task.getCompletedAt());
    }
    @Test
    @DisplayName("Reopening the task must be completedAt")
    void test_06(){
        Task task = new Task("Study java", "Practice test");
        task.completed();

        task.reopen();

        assertEquals(TaskStatus.TODO, task.getStatus());
        assertNull(task.getCompletedAt());
    }
    @Test
    @DisplayName("By cancelling the task, it must be completedAt")
    void test_07(){
        Task task = new Task("Study java", "Practice test");
        task.completed();

        task.cancel();

        assertEquals(TaskStatus.CANCELED, task.getStatus());
        assertNull(task.getCompletedAt());
    }
    @Test
    @DisplayName("Updating the plan must preserve the details of the tasks.")
    void test_08(){
        Task task = new Task("Study java", "Practice test");
        LocalDateTime originalCompletedAt = null;

        task.updatePlanning(
                TaskStatus.IN_PROGRESS,
                TaskPriority.HIGH,
                LocalDate.of(2026, 10, 30),
                null);

        assertEquals("Study java", task.getTitle());
        assertEquals("Practice test", task.getDescription());
        assertEquals(TaskStatus.IN_PROGRESS, task.getStatus());
        assertEquals(LocalDate.of(2026, 10, 30), task.getDueDate());
        assertEquals(originalCompletedAt, task.getCompletedAt());
    }
    @Test
    @DisplayName("Should assign a user to the task")
    void test_09(){
        Task task = new Task("Study Java", null);
        User assignee = new User("John", "john@email.com", "password");

        task.assignTo(assignee);

        assertEquals(assignee, task.getAssignee());
    }
    @Test
    @DisplayName("Should unassign a user from the task")
    void test_10(){
        Task task = new Task("Study Java", null);
        User assignee = new User("John", "john@email.com", "password");

        task.assignTo(assignee);
        task.assignTo((User)null);

        assertNull(task.getAssignee());
    }

    @Test
    @DisplayName("Should set the task creator")
    void test_11(){
        Task task = new Task("Study Java", null);
        User creator = new User("John", "john@email.com", "password");

        task.setCreatedBy(creator);

        assertEquals(creator, task.getCreatedBy());
    }
    @Test
    @DisplayName("Should reject a null task creator")
    void test_12(){
        Task task = new Task("Study Java", null);

        assertThrows(
                IllegalArgumentException.class,
                () -> task.setCreatedBy(null)
        );
    }
    @Test
    @DisplayName("Should prevent changing the task creator")
    void test_13(){
        Task task = new Task("Study Java", null);
        User creator = new User("John", "john@email.com", "password");
        User anotherUser = new User("Mary", "mary@email.com", "password");

        task.setCreatedBy(creator);

        assertThrows(
                IllegalStateException.class,
                () -> task.setCreatedBy(anotherUser)
        );

        assertEquals(creator, task.getCreatedBy());
    }
    @Test
    @DisplayName("Should add a subtask correctly")
    void test_14() {
        Task parent = new Task("Task principal", null);
        Task subtask = new Task("SubTask", null);

        parent.addSubtask(subtask);

        assertEquals(1, parent.getSubtasks().size());
        assertEquals(parent, subtask.getParentTask());
    }

    @Test
    @DisplayName("Should prevent adding a null subtask")
    void test_15() {
        Task parent = new Task("task principal", null);

        assertThrows(
                IllegalArgumentException.class,
                () -> parent.addSubtask(null)
        );
    }

    @Test
    @DisplayName("Should prevent a subtask from having nested subtasks")
    void test_16() {
        Task parent = new Task("Task principal", null);
        Task subtask = new Task("SubTask", null);
        Task nestedSubtask = new Task("SubTask nestled", null);

        parent.addSubtask(subtask);

        assertThrows(
                IllegalStateException.class,
                () -> subtask.addSubtask(nestedSubtask)
        );
    }

    @Test
    @DisplayName("Should prevent a subtask from having multiple parent tasks")
    void test_17() {
        Task parent1 = new Task("Task principal 1", null);
        Task parent2 = new Task("Task principal 2", null);
        Task subtask = new Task("SubTask", null);

        parent1.addSubtask(subtask);

        assertThrows(
                IllegalStateException.class,
                () -> parent2.addSubtask(subtask)
        );
    }

    @Test
    @DisplayName("Should associate task with a recurrence series")
    void test_18() {
        Project project = createProject();
        RecurrenceSeries series = createRecurrenceSeries(project);

        Task task = new Task("Study Java", null);
        task.assignTo(project);
        task.updatePlanning(
                TaskStatus.TODO,
                TaskPriority.MEDIUM,
                LocalDate.now(),
                null
        );

        task.associateWithRecurrenceSeries(series, 1);

        assertEquals(series, task.getRecurrenceSeries());
        assertEquals(1, task.getRecurrenceSequence());
    }

    @Test
    @DisplayName("Should reject null recurrence series")
    void test_19() {
        Task task = new Task("Study Java", null);

        task.assignTo(createProject());
        task.updatePlanning(
                TaskStatus.TODO,
                TaskPriority.MEDIUM,
                LocalDate.now(),
                null
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> task.associateWithRecurrenceSeries(null, 1)
        );
    }

    @Test
    @DisplayName("Should reject null recurrence sequence")
    void test_20() {
        Project project = createProject();
        RecurrenceSeries series = createRecurrenceSeries(project);

        Task task = new Task("Study Java", null);
        task.assignTo(project);
        task.updatePlanning(
                TaskStatus.TODO,
                TaskPriority.MEDIUM,
                LocalDate.now(),
                null
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> task.associateWithRecurrenceSeries(series, null)
        );
    }

    @Test
    @DisplayName("Should reject zero recurrence sequence")
    void test_21() {
        Project project = createProject();
        RecurrenceSeries series = createRecurrenceSeries(project);

        Task task = new Task("Study Java", null);
        task.assignTo(project);
        task.updatePlanning(
                TaskStatus.TODO,
                TaskPriority.MEDIUM,
                LocalDate.now(),
                null
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> task.associateWithRecurrenceSeries(series, 0)
        );
    }

    @Test
    @DisplayName("Should reject negative recurrence sequence")
    void test_22() {
        Project project = createProject();
        RecurrenceSeries series = createRecurrenceSeries(project);

        Task task = new Task("Study Java", null);
        task.assignTo(project);
        task.updatePlanning(
                TaskStatus.TODO,
                TaskPriority.MEDIUM,
                LocalDate.now(),
                null
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> task.associateWithRecurrenceSeries(series, -1)
        );
    }

    @Test
    @DisplayName("Should prevent associating task with another recurrence series")
    void test_23() {
        Project project = createProject();
        RecurrenceSeries firstSeries = createRecurrenceSeries(project);
        RecurrenceSeries secondSeries = createRecurrenceSeries(project);

        Task task = new Task("Study Java", null);
        task.assignTo(project);
        task.updatePlanning(
                TaskStatus.TODO,
                TaskPriority.MEDIUM,
                LocalDate.now(),
                null
        );

        task.associateWithRecurrenceSeries(firstSeries, 1);

        assertThrows(
                IllegalStateException.class,
                () -> task.associateWithRecurrenceSeries(secondSeries, 2)
        );

        assertEquals(firstSeries, task.getRecurrenceSeries());
    }

    @Test
    @DisplayName("Should prevent associating a subtask with a recurrence series")
    void test_24() {
        Project project = createProject();
        RecurrenceSeries series = createRecurrenceSeries(project);

        Task parent = new Task("Parent task", null);
        Task subtask = new Task("Subtask", null);

        parent.addSubtask(subtask);
        subtask.assignTo(project);
        subtask.updatePlanning(
                TaskStatus.TODO,
                TaskPriority.MEDIUM,
                LocalDate.now(),
                null
        );

        assertThrows(
                IllegalStateException.class,
                () -> subtask.associateWithRecurrenceSeries(series, 1)
        );
    }

    @Test
    @DisplayName("Should reject recurrence series from another project")
    void test_25() {
        Project taskProject = createProject();
        Project seriesProject = createProject();

        RecurrenceSeries series = createRecurrenceSeries(seriesProject);

        Task task = new Task("Study Java", null);
        task.assignTo(taskProject);
        task.updatePlanning(
                TaskStatus.TODO,
                TaskPriority.MEDIUM,
                LocalDate.now(),
                null
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> task.associateWithRecurrenceSeries(series, 1)
        );
    }

    @Test
    @DisplayName("Should reject recurring task without due date")
    void test_26() {
        Project project = createProject();
        RecurrenceSeries series = createRecurrenceSeries(project);

        Task task = new Task("Study Java", null);
        task.assignTo(project);

        assertThrows(
                IllegalStateException.class,
                () -> task.associateWithRecurrenceSeries(series, 1)
        );
    }
}
