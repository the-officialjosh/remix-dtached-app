package com.dtached.checkin.api.controller;

import com.dtached.auth.application.service.UserService;
import com.dtached.checkin.application.exception.CheckInNotFoundException;
import com.dtached.checkin.application.exception.IllegalCheckInTransitionException;
import com.dtached.checkin.application.service.CheckInResolveService;
import com.dtached.checkin.domain.entity.CheckInResolveReason;
import com.dtached.checkin.domain.entity.CheckInStatus;
import com.dtached.checkin.domain.entity.EventCheckIn;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.web.PageableHandlerMethodArgumentResolver;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;
import java.util.Map;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Happy + error mappings for {@link CheckInResolveController} (issue #866 H.8).
 * Uses standalone MockMvc (same pattern as {@link EventCheckInControllerTest})
 * so Spring Security @PreAuthorize wiring is bypassed — scope-based auth is
 * covered in the StaffPermissionEvaluator suite.
 */
@ExtendWith(MockitoExtension.class)
class CheckInResolveControllerTest {

    private static final UsernamePasswordAuthenticationToken AUTH =
            new UsernamePasswordAuthenticationToken("admin@dtached.com", null, List.of());

    private MockMvc mvc;
    private final ObjectMapper json = new ObjectMapper();

    @Mock CheckInResolveService service;
    @Mock UserService userService;
    @InjectMocks CheckInResolveController controller;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.standaloneSetup(controller)
                .setCustomArgumentResolvers(new PageableHandlerMethodArgumentResolver())
                .build();
    }

    private EventCheckIn row(Long id, CheckInStatus status) {
        EventCheckIn e = EventCheckIn.builder()
                .eventId(1L).playerId(10L).teamId(100L).divisionId(200L)
                .status(status)
                .build();
        e.setId(id);
        return e;
    }

    @Test
    void approve_happyPath_returnsResolveResponse() throws Exception {
        EventCheckIn approved = row(5L, CheckInStatus.CHECKED_IN);
        when(service.approve(eq(5L), any(), any())).thenReturn(approved);

        String body = json.writeValueAsString(Map.of("notes", "cleared"));
        mvc.perform(post("/api/events/1/check-in/5/approve")
                        .principal(AUTH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.checkInId").value(5))
                .andExpect(jsonPath("$.status").value("CHECKED_IN"));
    }

    @Test
    void deny_happyPath_mapsReasonToResponse() throws Exception {
        EventCheckIn denied = row(6L, CheckInStatus.DENIED);
        denied.setResolvedReason(CheckInResolveReason.CARD_REQUIRED);
        when(service.deny(eq(6L), any(), eq(CheckInResolveReason.CARD_REQUIRED), any()))
                .thenReturn(denied);

        String body = json.writeValueAsString(Map.of(
                "reason", "CARD_REQUIRED",
                "notes", "missing card"
        ));
        mvc.perform(post("/api/events/1/check-in/6/deny")
                        .principal(AUTH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.checkInId").value(6))
                .andExpect(jsonPath("$.status").value("DENIED"))
                .andExpect(jsonPath("$.resolvedReason").value("CARD_REQUIRED"));
    }

    @Test
    void approve_missingRow_returns404() throws Exception {
        when(service.approve(eq(999L), any(), any()))
                .thenThrow(new CheckInNotFoundException("nope"));

        mvc.perform(post("/api/events/1/check-in/999/approve")
                        .principal(AUTH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("CHECK_IN_NOT_FOUND"));
    }

    @Test
    void deny_illegalTransition_returns409() throws Exception {
        when(service.deny(eq(7L), any(), any(), any()))
                .thenThrow(new IllegalCheckInTransitionException("already checked in"));

        String body = json.writeValueAsString(Map.of("reason", "ADMIN_OVERRIDE"));
        mvc.perform(post("/api/events/1/check-in/7/deny")
                        .principal(AUTH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value("ILLEGAL_TRANSITION"));
    }

    @Test
    void deny_missingReason_returns400() throws Exception {
        // Validation fires before the service is hit (reason is @NotNull).
        mvc.perform(post("/api/events/1/check-in/8/deny")
                        .principal(AUTH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest());
    }
}
