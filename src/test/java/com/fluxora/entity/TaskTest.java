package com.fluxora.entity;

import com.fluxora.enums.TaskPriority;
import com.fluxora.enums.TaskStatus;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;

class TaskTest {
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
                LocalDate.of(2026, 10, 30));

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
}
