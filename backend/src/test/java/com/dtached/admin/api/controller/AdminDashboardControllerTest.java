package com.dtached.admin.api.controller;

import com.dtached.audit.api.response.ActivityFeedItemDTO;
import com.dtached.admin.api.response.DashboardStatsDTO;
import com.dtached.admin.application.service.AdminDashboardService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.LocalDateTime;
import java.util.List;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@ExtendWith(MockitoExtension.class)
class AdminDashboardControllerTest {

    private MockMvc mockMvc;

    @Mock private AdminDashboardService adminDashboardService;
    @InjectMocks private AdminDashboardController controller;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(controller).build();
    }

    @Test
    void getDashboard_shouldReturn200() throws Exception {
        DashboardStatsDTO stats = DashboardStatsDTO.builder()
                .totalPlayers(100L).totalTeams(10L).activeGames(50L).totalUsers(200L).build();
        when(adminDashboardService.getDashboardStats()).thenReturn(stats);

        mockMvc.perform(get("/api/admin/dashboard"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalPlayers").value(100))
                .andExpect(jsonPath("$.totalTeams").value(10));
    }

    @Test
    void getRecentActivity_shouldReturn200() throws Exception {
        ActivityFeedItemDTO item = ActivityFeedItemDTO.builder()
                .type("registration")
                .name("John Doe")
                .email("john@test.com")
                .role("PLAYER")
                .createdAt(LocalDateTime.now())
                .build();
        when(adminDashboardService.getRecentActivity()).thenReturn(List.of(item));

        mockMvc.perform(get("/api/admin/recent-activity"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].email").value("john@test.com"))
                .andExpect(jsonPath("$[0].type").value("registration"));
    }
}
