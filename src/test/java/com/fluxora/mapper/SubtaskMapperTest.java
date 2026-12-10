package com.fluxora.mapper;

import com.fluxora.entity.Task;
import com.fluxora.dto.response.SubtaskResponse;
import com.fluxora.enums.TaskPriority;
import com.fluxora.enums.TaskStatus;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class SubtaskMapperTest {

    @Test
    @DisplayName("Should map a subtask to response correctly")
    void test_01() {
        Task parent = new Task("Parent task", null);
        Task subtask = new Task("Study Java", "Review Spring Boot");

        parent.addSubtask(subtask);

        SubtaskResponse response = SubtaskMapper.toResponse(subtask);

        assertEquals(subtask.getId(), response.id());
        assertEquals("Study Java", response.title());
        assertEquals("Review Spring Boot", response.description());
        assertEquals(TaskStatus.TODO, response.status());
        assertEquals(TaskPriority.MEDIUM, response.priority());
        assertEquals(parent.getId(), response.parentTaskId());
        assertNull(response.assigneeId());
    }

    @Test
    @DisplayName("Should map a task without an assignee")
    void test_02() {
        Task task = new Task("Study Java", null);

        SubtaskResponse response = SubtaskMapper.toResponse(task);

        assertNull(response.parentTaskId());
        assertNull(response.assigneeId());
    }
}