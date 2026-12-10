
package com.fluxora.controller;

import com.fluxora.config.JwtAuthenticationFilter;
import com.fluxora.dto.request.SubtaskRequest;
import com.fluxora.dto.response.SubtaskResponse;
import com.fluxora.dto.request.SubtaskUpdateRequest;
import com.fluxora.enums.TaskPriority;
import com.fluxora.enums.TaskStatus;
import com.fluxora.exception.TaskNotFoundException;
import com.fluxora.service.SubtaskService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Collections;
import java.util.List;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(SubtaskController.class)
@AutoConfigureMockMvc(addFilters = false)
class SubtaskControllerTest {

    private static final String EMAIL = "test@fluxora.com";
    private static final Long PARENT_TASK_ID = 1L;

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private SubtaskService subtaskService;

    @MockitoBean
    private JwtAuthenticationFilter jwtAuthenticationFilter;

    private UsernamePasswordAuthenticationToken authentication() {
        return new UsernamePasswordAuthenticationToken(EMAIL, "password");
    }

    @Test
    @WithMockUser(username = EMAIL)
    @DisplayName("Should create a subtask and return 201 Created")
    void test_01() throws Exception {
        SubtaskRequest request = new SubtaskRequest(
                "Implement authentication",
                "Create authentication tests"
        );

        SubtaskResponse response = new SubtaskResponse(
                10L,
                "Implement authentication",
                "Create authentication tests",
                TaskStatus.TODO,
                TaskPriority.MEDIUM,
                null,
                PARENT_TASK_ID,
                null,
                null,
                null,
                null
        );

        when(subtaskService.create(PARENT_TASK_ID, request, EMAIL))
                .thenReturn(response);

        mockMvc.perform(post("/api/tasks/{taskId}/subtasks", PARENT_TASK_ID)
                        .principal(authentication())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "title": "Implement authentication",
                                  "description": "Create authentication tests"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(10))
                .andExpect(jsonPath("$.title").value("Implement authentication"))
                .andExpect(jsonPath("$.description").value("Create authentication tests"))
                .andExpect(jsonPath("$.status").value("TODO"))
                .andExpect(jsonPath("$.priority").value("MEDIUM"))
                .andExpect(jsonPath("$.parentTaskId").value(PARENT_TASK_ID));

        verify(subtaskService).create(PARENT_TASK_ID, request, EMAIL);
    }

    @Test
    @WithMockUser(username = EMAIL)
    @DisplayName("Should reject a subtask with a blank title")
    void test_02() throws Exception {
        mockMvc.perform(post("/api/tasks/{taskId}/subtasks", PARENT_TASK_ID)
                        .principal(authentication())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "title": "   ",
                                  "description": "Some description"
                                }
                                """))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(subtaskService);
    }

    @Test
    @WithMockUser(username = EMAIL)
    @DisplayName("Should reject a subtask title longer than 150 characters")
    void test_03() throws Exception {
        String title = "a".repeat(151);

        mockMvc.perform(post("/api/tasks/{taskId}/subtasks", PARENT_TASK_ID)
                        .principal(authentication())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "title": "%s",
                                  "description": "Some description"
                                }
                                """.formatted(title)))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(subtaskService);
    }

    @Test
    @WithMockUser(username = EMAIL)
    @DisplayName("Should reject a subtask description longer than 1000 characters")
    void test_04() throws Exception {
        String description = "a".repeat(1001);

        mockMvc.perform(post("/api/tasks/{taskId}/subtasks", PARENT_TASK_ID)
                        .principal(authentication())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "title": "Valid title",
                                  "description": "%s"
                                }
                                """.formatted(description)))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(subtaskService);
    }

    @Test
    @WithMockUser(username = EMAIL)
    @DisplayName("Should reject a request without a title")
    void test_05() throws Exception {
        mockMvc.perform(post("/api/tasks/{taskId}/subtasks", PARENT_TASK_ID)
                        .principal(authentication())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(subtaskService);
    }

    @Test
    @WithMockUser(username = EMAIL)
    @DisplayName("Should list subtasks and return 200 OK")
    void test_06() throws Exception {
        Pageable pageable = PageRequest.of(0, 10);

        SubtaskResponse subtask1 = new SubtaskResponse(
                10L,
                "Implement authentication",
                "Create authentication tests",
                TaskStatus.TODO,
                TaskPriority.MEDIUM,
                null,
                PARENT_TASK_ID,
                null,
                null,
                null,
                null
        );

        SubtaskResponse subtask2 = new SubtaskResponse(
                11L,
                "Create documentation",
                "Document the authentication flow",
                TaskStatus.IN_PROGRESS,
                TaskPriority.HIGH,
                null,
                PARENT_TASK_ID,
                null,
                null,
                null,
                null
        );

        Page<SubtaskResponse> response = new PageImpl<>(
                List.of(subtask1, subtask2),
                pageable,
                2
        );

        when(subtaskService.findAll(PARENT_TASK_ID, EMAIL, pageable))
                .thenReturn(response);

        mockMvc.perform(get("/api/tasks/{taskId}/subtasks", PARENT_TASK_ID)
                        .principal(authentication())
                        .param("page", "0")
                        .param("size", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(2))
                .andExpect(jsonPath("$.content[0].id").value(10))
                .andExpect(jsonPath("$.content[0].title")
                        .value("Implement authentication"))
                .andExpect(jsonPath("$.content[1].id").value(11))
                .andExpect(jsonPath("$.content[1].title")
                        .value("Create documentation"))
                .andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.totalPages").value(1));

        verify(subtaskService).findAll(PARENT_TASK_ID, EMAIL, pageable);
    }
    @Test
    @WithMockUser(username = EMAIL)
    @DisplayName("Should return an empty page when there are no subtasks")
    void test_07() throws Exception {
        Pageable pageable = PageRequest.of(0, 10);

        Page<SubtaskResponse> response = new PageImpl<>(
                Collections.emptyList(),
                pageable,
                0
        );

        when(subtaskService.findAll(PARENT_TASK_ID, EMAIL, pageable))
                .thenReturn(response);

        mockMvc.perform(get("/api/tasks/{taskId}/subtasks", PARENT_TASK_ID)
                        .principal(authentication())
                        .param("page", "0")
                        .param("size", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(0))
                .andExpect(jsonPath("$.totalElements").value(0))
                .andExpect(jsonPath("$.totalPages").value(0));

        verify(subtaskService).findAll(PARENT_TASK_ID, EMAIL, pageable);
    }
    @Test
    @WithMockUser(username = EMAIL)
    @DisplayName("Should forward pagination and sorting parameters")
    void test_08() throws Exception {
        Pageable pageable = PageRequest.of(
                1,
                5,
                org.springframework.data.domain.Sort.by(
                        org.springframework.data.domain.Sort.Direction.DESC,
                        "createdAt"
                )
        );

        when(subtaskService.findAll(PARENT_TASK_ID, EMAIL, pageable))
                .thenReturn(new PageImpl<>(
                        Collections.emptyList(),
                        pageable,
                        0
                ));

        mockMvc.perform(get("/api/tasks/{taskId}/subtasks", PARENT_TASK_ID)
                        .principal(authentication())
                        .param("page", "1")
                        .param("size", "5")
                        .param("sort", "createdAt,desc"))
                .andExpect(status().isOk());

        verify(subtaskService).findAll(PARENT_TASK_ID, EMAIL, pageable);
    }
    @Test
    @WithMockUser(username = EMAIL)
    @DisplayName("Should return 400 when trying to list subtasks of another subtask")
    void test_09() throws Exception {
        when(subtaskService.findAll(
                eq(PARENT_TASK_ID),
                eq(EMAIL),
                any(Pageable.class)
        )).thenThrow(new org.springframework.web.server.ResponseStatusException(
                org.springframework.http.HttpStatus.BAD_REQUEST,
                "A subtask cannot have subtasks"
        ));

        mockMvc.perform(get("/api/tasks/{taskId}/subtasks", PARENT_TASK_ID)
                        .principal(authentication())
                        .param("page", "0")
                        .param("size", "10"))
                .andExpect(status().isBadRequest());

        verify(subtaskService).findAll(
                eq(PARENT_TASK_ID),
                eq(EMAIL),
                any(Pageable.class)
        );
    }
    @Test
    @WithMockUser(username = EMAIL)
    @DisplayName("Should update a subtask and return 200 OK")
    void test_10() throws Exception {
        SubtaskResponse response = new SubtaskResponse(
                10L,
                "Updated title",
                "Updated description",
                TaskStatus.IN_PROGRESS,
                TaskPriority.HIGH,
                null,
                PARENT_TASK_ID,
                null,
                null,
                null,
                null
        );

        when(subtaskService.update(
                eq(PARENT_TASK_ID),
                eq(10L),
                any(SubtaskUpdateRequest.class),
                eq(EMAIL)
        )).thenReturn(response);

        mockMvc.perform(put(
                        "/api/tasks/{taskId}/subtasks/{subtaskId}",
                        PARENT_TASK_ID,
                        10L
                )
                        .principal(authentication())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                    {
                        "title": "Updated title",
                        "description": "Updated description",
                        "status": "IN_PROGRESS",
                        "priority": "HIGH"
                    }
                    """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(10))
                .andExpect(jsonPath("$.title").value("Updated title"))
                .andExpect(jsonPath("$.description").value("Updated description"))
                .andExpect(jsonPath("$.status").value("IN_PROGRESS"))
                .andExpect(jsonPath("$.priority").value("HIGH"))
                .andExpect(jsonPath("$.parentTaskId").value(PARENT_TASK_ID));

        verify(subtaskService).update(
                eq(PARENT_TASK_ID),
                eq(10L),
                any(SubtaskUpdateRequest.class),
                eq(EMAIL)
        );
    }
    @Test
    @WithMockUser(username = EMAIL)
    @DisplayName("Should reject an update with a blank title")
    void test_11() throws Exception {
        mockMvc.perform(put(
                        "/api/tasks/{taskId}/subtasks/{subtaskId}",
                        PARENT_TASK_ID,
                        10L
                )
                        .principal(authentication())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                    {
                        "title": "   ",
                        "description": "Updated description",
                        "status": "IN_PROGRESS",
                        "priority": "HIGH"
                    }
                    """))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(subtaskService);
    }
    @Test
    @WithMockUser(username = EMAIL)
    @DisplayName("Should reject an update with a title longer than 150 characters")
    void test_12() throws Exception {
        String title = "a".repeat(151);

        mockMvc.perform(put(
                        "/api/tasks/{taskId}/subtasks/{subtaskId}",
                        PARENT_TASK_ID,
                        10L
                )
                        .principal(authentication())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                    {
                        "title": "%s",
                        "description": "Updated description"
                    }
                    """.formatted(title)))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(subtaskService);
    }
    @Test
    @WithMockUser(username = EMAIL)
    @DisplayName("Should reject an update with a description longer than 1000 characters")
    void test_13() throws Exception {
        String description = "a".repeat(1001);

        mockMvc.perform(put(
                        "/api/tasks/{taskId}/subtasks/{subtaskId}",
                        PARENT_TASK_ID,
                        10L
                )
                        .principal(authentication())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                    {
                        "title": "Updated title",
                        "description": "%s"
                    }
                    """.formatted(description)))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(subtaskService);
    }
    @Test
    @WithMockUser(username = EMAIL)
    @DisplayName("Should reject an update request without a title")
    void test_14() throws Exception {
        mockMvc.perform(put(
                        "/api/tasks/{taskId}/subtasks/{subtaskId}",
                        PARENT_TASK_ID,
                        10L
                )
                        .principal(authentication())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                    {
                        "description": "Updated description",
                        "status": "IN_PROGRESS",
                        "priority": "HIGH"
                    }
                    """))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(subtaskService);
    }
    @Test
    @WithMockUser(username = EMAIL)
    @DisplayName("Should reject an update with an invalid status")
    void test_15() throws Exception {
        mockMvc.perform(put(
                        "/api/tasks/{taskId}/subtasks/{subtaskId}",
                        PARENT_TASK_ID,
                        10L
                )
                        .principal(authentication())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                    {
                        "title": "Updated title",
                        "description": "Updated description",
                        "status": "INVALID_STATUS",
                        "priority": "HIGH"
                    }
                    """))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(subtaskService);
    }
    @Test
    @WithMockUser(username = EMAIL)
    @DisplayName("Should reject an update with an invalid priority")
    void test_16() throws Exception {
        mockMvc.perform(put(
                        "/api/tasks/{taskId}/subtasks/{subtaskId}",
                        PARENT_TASK_ID,
                        10L
                )
                        .principal(authentication())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                    {
                        "title": "Updated title",
                        "description": "Updated description",
                        "status": "IN_PROGRESS",
                        "priority": "INVALID_PRIORITY"
                    }
                    """))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(subtaskService);
    }
    @Test
    @WithMockUser(username = EMAIL)
    @DisplayName("Should accept an update with a null description")
    void test_17() throws Exception {
        SubtaskResponse response = new SubtaskResponse(
                10L,
                "Updated title",
                null,
                TaskStatus.TODO,
                TaskPriority.MEDIUM,
                null,
                PARENT_TASK_ID,
                null,
                null,
                null,
                null
        );

        when(subtaskService.update(
                eq(PARENT_TASK_ID),
                eq(10L),
                any(SubtaskUpdateRequest.class),
                eq(EMAIL)
        )).thenReturn(response);

        mockMvc.perform(put(
                        "/api/tasks/{taskId}/subtasks/{subtaskId}",
                        PARENT_TASK_ID,
                        10L
                )
                        .principal(authentication())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                    {
                        "title": "Updated title",
                        "description": null
                    }
                    """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Updated title"))
                .andExpect(jsonPath("$.description").doesNotExist());

        verify(subtaskService).update(
                eq(PARENT_TASK_ID),
                eq(10L),
                any(SubtaskUpdateRequest.class),
                eq(EMAIL)
        );
    }
    @Test
    @WithMockUser(username = EMAIL)
    @DisplayName("Should reject malformed JSON when updating a subtask")
    void test_18() throws Exception {
        mockMvc.perform(put(
                        "/api/tasks/{taskId}/subtasks/{subtaskId}",
                        PARENT_TASK_ID,
                        10L
                )
                        .principal(authentication())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                    {
                        "title": "Updated title",
                    """))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(subtaskService);
    }
    @Test
    @WithMockUser(username = EMAIL)
    @DisplayName("Should return 404 when subtask is not found")
    void test_19() throws Exception {
        when(subtaskService.update(
                eq(PARENT_TASK_ID),
                eq(10L),
                any(SubtaskUpdateRequest.class),
                eq(EMAIL)
        )).thenThrow(new TaskNotFoundException(10L));

        mockMvc.perform(put(
                        "/api/tasks/{taskId}/subtasks/{subtaskId}",
                        PARENT_TASK_ID,
                        10L
                )
                        .principal(authentication())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                    {
                        "title": "Updated title",
                        "description": "Updated description"
                    }
                    """))
                .andExpect(status().isNotFound());

        verify(subtaskService).update(
                eq(PARENT_TASK_ID),
                eq(10L),
                any(SubtaskUpdateRequest.class),
                eq(EMAIL)
        );
    }
    @Test
    @WithMockUser(username = EMAIL)
    @DisplayName("Should return the status from ResponseStatusException")
    void test_20() throws Exception {
        when(subtaskService.update(
                eq(PARENT_TASK_ID),
                eq(10L),
                any(SubtaskUpdateRequest.class),
                eq(EMAIL)
        )).thenThrow(new org.springframework.web.server.ResponseStatusException(
                org.springframework.http.HttpStatus.BAD_REQUEST,
                "Invalid subtask update"
        ));

        mockMvc.perform(put(
                        "/api/tasks/{taskId}/subtasks/{subtaskId}",
                        PARENT_TASK_ID,
                        10L
                )
                        .principal(authentication())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                    {
                        "title": "Updated title",
                        "description": "Updated description"
                    }
                    """))
                .andExpect(status().isBadRequest());

        verify(subtaskService).update(
                eq(PARENT_TASK_ID),
                eq(10L),
                any(SubtaskUpdateRequest.class),
                eq(EMAIL)
        );
    }
}
