package com.dtached.event.api.controller;

import com.dtached.coach.application.service.CoachPaymentQueryService;
import com.dtached.payment.api.response.CoachPaymentDashboardResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;

import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * {@code @WebMvcTest}-style standalone tests for {@link EventPaymentController}.
 * Verifies that authorized coaches can view their event, unauthorized coaches get
 * 403 (service throws AccessDeniedException), and admins can view any event.
 * Issue #825.
 */
@ExtendWith(MockitoExtension.class)
class EventPaymentControllerTest {

    private MockMvc mockMvc;

    @Mock
    private CoachPaymentQueryService coachPaymentQueryService;

    @InjectMocks
    private EventPaymentController controller;

    private static final Long EVENT_ID = 42L;

    private static final UsernamePasswordAuthenticationToken COACH_AUTH =
            new UsernamePasswordAuthenticationToken(
                    "coach@test.com", null,
                    List.of(new SimpleGrantedAuthority("ROLE_COACH")));

    private static final UsernamePasswordAuthenticationToken ADMIN_AUTH =
            new UsernamePasswordAuthenticationToken(
                    "admin@test.com", null,
                    List.of(new SimpleGrantedAuthority("ROLE_ADMIN")));

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(new com.dtached.config.GlobalExceptionHandler())
                .build();
    }

    private CoachPaymentDashboardResponse sampleResponse() {
        CoachPaymentDashboardResponse.Entry entry = new CoachPaymentDashboardResponse.Entry(
                1L, 50_000, "CAD", "COMPLETED", "TEAM_ENTRY",
                null, "Blue Dragons", null, null,
                null, null, null, null);
        CoachPaymentDashboardResponse.Totals totals =
                new CoachPaymentDashboardResponse.Totals(1, 50_000, 0, 1, 0);
        return new CoachPaymentDashboardResponse(List.of(entry), totals);
    }

    @Test
    void authorizedCoach_canViewOwnEventPayments() throws Exception {
        when(coachPaymentQueryService.listForEvent(
                eq(EVENT_ID), eq("coach@test.com"), eq(false)))
                .thenReturn(sampleResponse());

        mockMvc.perform(get("/api/events/{id}/payments", EVENT_ID)
                        .principal(COACH_AUTH))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totals.totalCount").value(1))
                .andExpect(jsonPath("$.payments[0].status").value("COMPLETED"));

        verify(coachPaymentQueryService).listForEvent(EVENT_ID, "coach@test.com", false);
    }

    @Test
    void coach_receives403_whenNotMemberOfAnyTeamInEvent() throws Exception {
        when(coachPaymentQueryService.listForEvent(
                eq(EVENT_ID), eq("coach@test.com"), eq(false)))
                .thenThrow(new AccessDeniedException(
                        "Coach does not manage a team registered for event " + EVENT_ID));

        mockMvc.perform(get("/api/events/{id}/payments", EVENT_ID)
                        .principal(COACH_AUTH))
                .andExpect(status().isForbidden());
    }

    @Test
    void admin_canViewAnyEventPayments() throws Exception {
        when(coachPaymentQueryService.listForEvent(
                eq(EVENT_ID), eq("admin@test.com"), eq(true)))
                .thenReturn(sampleResponse());

        mockMvc.perform(get("/api/events/{id}/payments", EVENT_ID)
                        .principal(ADMIN_AUTH))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totals.totalCount").value(1));

        verify(coachPaymentQueryService).listForEvent(EVENT_ID, "admin@test.com", true);
    }

}
