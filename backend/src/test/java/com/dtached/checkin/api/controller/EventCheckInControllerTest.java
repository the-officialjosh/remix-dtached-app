package com.dtached.checkin.api.controller;

import com.dtached.auth.application.service.UserService;
import com.dtached.auth.domain.entity.User;
import com.dtached.checkin.application.exception.DuplicateCheckInException;
import com.dtached.checkin.application.service.EventCheckInService;
import com.dtached.checkin.application.service.EventCheckInService.CheckInStatsSummary;
import com.dtached.checkin.application.service.EventCheckInService.RecordCheckInCommand;
import com.dtached.checkin.domain.entity.CheckInStatus;
import com.dtached.checkin.domain.entity.EventCheckIn;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.web.PageableHandlerMethodArgumentResolver;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;
import java.util.Map;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Covers the happy paths, duplicate→409 mapping, list filter wiring, and
 * stats response shape for {@link EventCheckInController}. Uses standalone
 * MockMvc (same pattern as the uniform-request suite) so Spring Security's
 * @PreAuthorize wiring is bypassed — the scope-based authorization is
 * covered in {@code StaffPermissionEvaluator} tests elsewhere.
 */
@ExtendWith(MockitoExtension.class)
class EventCheckInControllerTest {

    private static final UsernamePasswordAuthenticationToken AUTH =
            new UsernamePasswordAuthenticationToken("staff@dtached.com", null, List.of());

    private MockMvc mvc;
    private final ObjectMapper json = new ObjectMapper();

    @Mock EventCheckInService service;
    @Mock UserService userService;
    @InjectMocks EventCheckInController controller;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.standaloneSetup(controller)
                .setCustomArgumentResolvers(new PageableHandlerMethodArgumentResolver())
                .build();
    }

    @Test
    void record_happyPath_returnsDto() throws Exception {
        User user = User.builder().build();
        user.setId(7L);
        when(userService.findByEmail("staff@dtached.com")).thenReturn(user);

        EventCheckIn saved = EventCheckIn.builder()
                .eventId(1L).playerId(10L).teamId(100L).divisionId(200L)
                .status(CheckInStatus.CHECKED_IN)
                .checkedInByUserId(7L)
                .build();
        saved.setId(99L);
        when(service.recordCheckIn(any(RecordCheckInCommand.class))).thenReturn(saved);

        String body = json.writeValueAsString(Map.of(
                "playerId", 10,
                "teamId", 100,
                "divisionId", 200,
                "status", "CHECKED_IN"
        ));

        mvc.perform(post("/api/events/1/check-in")
                        .principal(AUTH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.checkInId").value(99))
                .andExpect(jsonPath("$.status").value("CHECKED_IN"))
                .andExpect(jsonPath("$.checkedInByUserId").value(7));
    }

    @Test
    void record_duplicate_returns409() throws Exception {
        when(userService.findByEmail(any())).thenReturn(null);
        when(service.recordCheckIn(any(RecordCheckInCommand.class)))
                .thenThrow(new DuplicateCheckInException("already exists"));

        String body = json.writeValueAsString(Map.of(
                "playerId", 10,
                "teamId", 100,
                "divisionId", 200
        ));

        mvc.perform(post("/api/events/1/check-in")
                        .principal(AUTH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value("DUPLICATE_CHECK_IN"));
    }

    @Test
    void list_honoursStatusFilter() throws Exception {
        EventCheckIn row = EventCheckIn.builder()
                .eventId(1L).playerId(10L).teamId(100L).divisionId(200L)
                .status(CheckInStatus.PENDING)
                .build();
        row.setId(5L);
        when(service.listByStatus(eq(1L), eq(CheckInStatus.PENDING), any()))
                .thenReturn(new PageImpl<>(List.of(row), PageRequest.of(0, 20), 1));

        mvc.perform(get("/api/events/1/check-ins")
                        .principal(AUTH)
                        .param("status", "PENDING"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.results[0].checkInId").value(5))
                .andExpect(jsonPath("$.results[0].status").value("PENDING"))
                .andExpect(jsonPath("$.totalCount").value(1));

        verify(service).listByStatus(eq(1L), eq(CheckInStatus.PENDING), any());
    }

    @Test
    void stats_returnsAggregateShape() throws Exception {
        when(service.statsFor(1L)).thenReturn(new CheckInStatsSummary(12L, 3L, 2L, 1L));

        mvc.perform(get("/api/events/1/check-in/stats").principal(AUTH))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalCheckedIn").value(12))
                .andExpect(jsonPath("$.totalPending").value(3))
                .andExpect(jsonPath("$.totalFlagged").value(2))
                .andExpect(jsonPath("$.totalDenied").value(1))
                .andExpect(jsonPath("$.totalPlayers").value(18))
                .andExpect(jsonPath("$.percentageComplete").value(12.0 * 100.0 / 18.0));
    }
}
