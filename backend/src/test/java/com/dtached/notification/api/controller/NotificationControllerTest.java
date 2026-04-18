package com.dtached.notification.api.controller;

import com.dtached.notification.api.response.NotificationDTO;
import com.dtached.notification.application.service.NotificationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@ExtendWith(MockitoExtension.class)
class NotificationControllerTest {

    private MockMvc mockMvc;
    private static final UsernamePasswordAuthenticationToken AUTH =
            new UsernamePasswordAuthenticationToken("test@test.com", null, List.of());

    @Mock private NotificationService notificationService;
    @InjectMocks private NotificationController controller;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(controller).build();
    }

    @Test
    void getNotifications_shouldReturn200() throws Exception {
        NotificationDTO dto = NotificationDTO.builder()
                .id(1L).type("ALERT").title("Test").isRead(false).build();
        when(notificationService.getUserIdByEmail("test@test.com")).thenReturn(1L);
        when(notificationService.getNotifications(1L)).thenReturn(List.of(dto));

        mockMvc.perform(get("/api/notifications").principal(AUTH))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].type").value("ALERT"));
    }

    @Test
    void getUnreadCount_shouldReturn200() throws Exception {
        when(notificationService.getUserIdByEmail("test@test.com")).thenReturn(1L);
        when(notificationService.getUnreadCount(1L)).thenReturn(5L);

        mockMvc.perform(get("/api/notifications/unread-count").principal(AUTH))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.count").value(5));
    }

    @Test
    void markAllRead_shouldReturn200() throws Exception {
        when(notificationService.getUserIdByEmail("test@test.com")).thenReturn(1L);

        mockMvc.perform(put("/api/notifications/read-all").principal(AUTH))
                .andExpect(status().isOk());

        verify(notificationService).markAllRead(1L);
    }

    // ── DELETE endpoints — status 204 (pinned from #457 refactor) ──

    @Test
    void deleteNotification_shouldReturn204() throws Exception {
        when(notificationService.getUserIdByEmail("test@test.com")).thenReturn(1L);

        mockMvc.perform(delete("/api/notifications/99").principal(AUTH))
                .andExpect(status().isNoContent());

        verify(notificationService).deleteNotification(1L, 99L);
    }

    @Test
    void clearNotifications_shouldReturn204() throws Exception {
        when(notificationService.getUserIdByEmail("test@test.com")).thenReturn(1L);

        mockMvc.perform(delete("/api/notifications/clear").principal(AUTH))
                .andExpect(status().isNoContent());

        verify(notificationService).clearNotifications(1L);
    }
}
