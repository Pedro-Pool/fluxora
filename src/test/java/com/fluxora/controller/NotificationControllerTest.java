package com.fluxora.controller;

import com.fluxora.config.JwtAuthenticationFilter;
import com.fluxora.dto.response.NotificationResponse;
import com.fluxora.enums.NotificationFilter;
import com.fluxora.service.NotificationService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.List;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(NotificationController.class)
@AutoConfigureMockMvc(addFilters = false)
class NotificationControllerTest {

    private static final String EMAIL = "test@fluxora.com";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private NotificationService notificationService;

    @MockitoBean
    private JwtAuthenticationFilter jwtAuthenticationFilter;

    private UsernamePasswordAuthenticationToken authentication() {
        return new UsernamePasswordAuthenticationToken(EMAIL, "password");
    }

    private NotificationResponse createNotification() {
        return new NotificationResponse(
                1L,
                10L,
                "Task reminder",
                "Your task is due soon",
                Instant.parse("2026-12-14T10:00:00Z"),
                null,
                false,
                true
        );
    }

    private Page<NotificationResponse> createPage() {
        return new PageImpl<>(
                List.of(createNotification()),
                PageRequest.of(0, 10),
                1
        );
    }

    @Test
    @WithMockUser(username = EMAIL)
    @DisplayName("Should list notifications without filter")
    void test_01() throws Exception {
        when(notificationService.findAll(
                isNull(),
                any(),
                eq(EMAIL)
        )).thenReturn(createPage());

        mockMvc.perform(get("/api/notifications")
                        .principal(authentication()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].id").value(1))
                .andExpect(jsonPath("$.content[0].title").value("Task reminder"));

        verify(notificationService).findAll(
                isNull(),
                any(),
                eq(EMAIL)
        );
    }

    @Test
    @WithMockUser(username = EMAIL)
    @DisplayName("Should list notifications with ALL filter")
    void test_02() throws Exception {
        when(notificationService.findAll(
                eq(NotificationFilter.ALL),
                any(),
                eq(EMAIL)
        )).thenReturn(createPage());

        mockMvc.perform(get("/api/notifications")
                        .param("filter", "ALL")
                        .principal(authentication()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1));

        verify(notificationService).findAll(
                eq(NotificationFilter.ALL),
                any(),
                eq(EMAIL)
        );
    }

    @Test
    @WithMockUser(username = EMAIL)
    @DisplayName("Should list unread notifications")
    void test_03() throws Exception {
        when(notificationService.findAll(
                eq(NotificationFilter.UNREAD),
                any(),
                eq(EMAIL)
        )).thenReturn(createPage());

        mockMvc.perform(get("/api/notifications")
                        .param("filter", "UNREAD")
                        .principal(authentication()))
                .andExpect(status().isOk());

        verify(notificationService).findAll(
                eq(NotificationFilter.UNREAD),
                any(),
                eq(EMAIL)
        );
    }

    @Test
    @WithMockUser(username = EMAIL)
    @DisplayName("Should list read notifications")
    void test_04() throws Exception {
        when(notificationService.findAll(
                eq(NotificationFilter.READ),
                any(),
                eq(EMAIL)
        )).thenReturn(createPage());

        mockMvc.perform(get("/api/notifications")
                        .param("filter", "READ")
                        .principal(authentication()))
                .andExpect(status().isOk());

        verify(notificationService).findAll(
                eq(NotificationFilter.READ),
                any(),
                eq(EMAIL)
        );
    }

    @Test
    @WithMockUser(username = EMAIL)
    @DisplayName("Should apply pagination parameters")
    void test_05() throws Exception {
        when(notificationService.findAll(
                isNull(),
                any(),
                eq(EMAIL)
        )).thenReturn(createPage());

        mockMvc.perform(get("/api/notifications")
                        .param("page", "2")
                        .param("size", "5")
                        .principal(authentication()))
                .andExpect(status().isOk());

        verify(notificationService).findAll(
                isNull(),
                eq(PageRequest.of(2, 5)),
                eq(EMAIL)
        );
    }

    @Test
    @WithMockUser(username = EMAIL)
    @DisplayName("Should reject negative page")
    void test_06() throws Exception {
        mockMvc.perform(get("/api/notifications")
                        .param("page", "-1")
                        .principal(authentication()))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(notificationService);
    }

    @Test
    @WithMockUser(username = EMAIL)
    @DisplayName("Should reject zero page size")
    void test_07() throws Exception {
        mockMvc.perform(get("/api/notifications")
                        .param("size", "0")
                        .principal(authentication()))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(notificationService);
    }

    @Test
    @WithMockUser(username = EMAIL)
    @DisplayName("Should mark notification as read")
    void test_08() throws Exception {
        NotificationResponse notification = createNotification();

        when(notificationService.markAsRead(1L, EMAIL))
                .thenReturn(notification);

        mockMvc.perform(patch("/api/notifications/{id}/read", 1L)
                        .principal(authentication()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.title").value("Task reminder"));

        verify(notificationService).markAsRead(1L, EMAIL);
    }

    @Test
    @WithMockUser(username = EMAIL)
    @DisplayName("Should return updated notification data")
    void test_09() throws Exception {
        NotificationResponse notification = new NotificationResponse(
                1L,
                10L,
                "Task reminder",
                "Your task is due soon",
                Instant.parse("2026-12-14T10:00:00Z"),
                Instant.parse("2026-12-14T10:05:00Z"),
                true,
                true
        );

        when(notificationService.markAsRead(1L, EMAIL))
                .thenReturn(notification);

        mockMvc.perform(patch("/api/notifications/{id}/read", 1L)
                        .principal(authentication()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.read").value(true))
                .andExpect(jsonPath("$.readAt").exists());

        verify(notificationService).markAsRead(1L, EMAIL);
    }

    @Test
    @WithMockUser(username = EMAIL)
    @DisplayName("Should mark all notifications as read")
    void test_10() throws Exception {
        when(notificationService.markAllAsRead(EMAIL))
                .thenReturn(5);

        mockMvc.perform(patch("/api/notifications/read-all")
                        .principal(authentication()))
                .andExpect(status().isOk())
                .andExpect(content().string("5"));

        verify(notificationService).markAllAsRead(EMAIL);
    }

    @Test
    @WithMockUser(username = EMAIL)
    @DisplayName("Should return zero when there are no unread notifications")
    void test_11() throws Exception {
        when(notificationService.markAllAsRead(EMAIL))
                .thenReturn(0);

        mockMvc.perform(patch("/api/notifications/read-all")
                        .principal(authentication()))
                .andExpect(status().isOk())
                .andExpect(content().string("0"));

        verify(notificationService).markAllAsRead(EMAIL);
    }

    @Test
    @WithMockUser(username = EMAIL)
    @DisplayName("Should count unread notifications")
    void test_12() throws Exception {
        when(notificationService.countUnread(EMAIL))
                .thenReturn(3L);

        mockMvc.perform(get("/api/notifications/unread/count")
                        .principal(authentication()))
                .andExpect(status().isOk())
                .andExpect(content().string("3"));

        verify(notificationService).countUnread(EMAIL);
    }

    @Test
    @WithMockUser(username = EMAIL)
    @DisplayName("Should return zero unread notifications")
    void test_13() throws Exception {
        when(notificationService.countUnread(EMAIL))
                .thenReturn(0L);

        mockMvc.perform(get("/api/notifications/unread/count")
                        .principal(authentication()))
                .andExpect(status().isOk())
                .andExpect(content().string("0"));

        verify(notificationService).countUnread(EMAIL);
    }

    @Test
    @WithMockUser(username = EMAIL)
    @DisplayName("Should delete notification")
    void test_14() throws Exception {
        doNothing().when(notificationService).delete(1L, EMAIL);

        mockMvc.perform(delete("/api/notifications/{id}", 1L)
                        .principal(authentication()))
                .andExpect(status().isNoContent());

        verify(notificationService).delete(1L, EMAIL);
    }

    @Test
    @WithMockUser(username = EMAIL)
    @DisplayName("Should delete all notifications")
    void test_15() throws Exception {
        when(notificationService.deleteAll(EMAIL))
                .thenReturn(5);

        mockMvc.perform(delete("/api/notifications")
                        .principal(authentication()))
                .andExpect(status().isOk())
                .andExpect(content().string("5"));

        verify(notificationService).deleteAll(EMAIL);
    }

    @Test
    @WithMockUser(username = EMAIL)
    @DisplayName("Should return zero when there are no notifications to delete")
    void test_16() throws Exception {
        when(notificationService.deleteAll(EMAIL))
                .thenReturn(0);

        mockMvc.perform(delete("/api/notifications")
                        .principal(authentication()))
                .andExpect(status().isOk())
                .andExpect(content().string("0"));

        verify(notificationService).deleteAll(EMAIL);
    }
}