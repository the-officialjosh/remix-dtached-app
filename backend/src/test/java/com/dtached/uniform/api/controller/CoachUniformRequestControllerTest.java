package com.dtached.uniform.api.controller;

import com.dtached.auth.application.service.UserService;
import com.dtached.auth.domain.entity.User;
import com.dtached.config.GlobalExceptionHandler;
import com.dtached.team.application.service.TeamAuthorizationHelper;
import com.dtached.team.domain.entity.Team;
import com.dtached.uniform.api.dto.response.UniformRequestResponse;
import com.dtached.uniform.api.mapper.UniformRequestMapper;
import com.dtached.uniform.application.service.UniformRequestService;
import com.dtached.uniform.domain.entity.UniformRequest;
import com.dtached.uniform.domain.enums.UniformRequestStatus;
import com.dtached.uniform.infrastructure.repository.UniformTemplateRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Covers the team-scoped authorization guards on every coach uniform-request
 * endpoint. The IDOR the guards prevent is the whole point of these tests —
 * for each endpoint we assert that the guard is invoked with the correct
 * (email, teamId) pair and that a denial from the helper short-circuits to
 * 403 without reaching the service mutation.
 */
@ExtendWith(MockitoExtension.class)
class CoachUniformRequestControllerTest {

    private static final String COACH_EMAIL = "coach@dtached.com";
    private static final UsernamePasswordAuthenticationToken AUTH =
            new UsernamePasswordAuthenticationToken(COACH_EMAIL, null, List.of());

    private MockMvc mvc;

    @Mock UniformRequestService service;
    @Mock UniformRequestMapper mapper;
    @Mock UniformTemplateRepository templateRepo;
    @Mock UserService userService;
    @Mock TeamAuthorizationHelper teamAuthHelper;
    @InjectMocks CoachUniformRequestController controller;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    private UniformRequest requestForTeam(long requestId, long teamId) {
        Team team = Team.builder().name("Raiders").build();
        team.setId(teamId);
        UniformRequest req = UniformRequest.builder()
                .team(team).status(UniformRequestStatus.DRAFT).build();
        req.setId(requestId);
        return req;
    }

    private UniformRequestResponse stubDto(long requestId, long teamId) {
        return new UniformRequestResponse(
                requestId, teamId, "Raiders", UniformRequestStatus.DRAFT,
                null, null, null, null, null,
                null, null, null, null, null, null, null, null, null, null,
                null, null, null, null, null, List.of(), List.of());
    }

    // ─── openDraft ────────────────────────────────────────────────

    @Test
    void openDraft_denied_whenNotHeadCoach() throws Exception {
        doThrow(new AccessDeniedException("Only the Head Coach can perform this action"))
                .when(teamAuthHelper).requireHeadCoach(COACH_EMAIL, 55L);

        mvc.perform(post("/api/coach/uniform-requests/teams/55/draft")
                        .principal(AUTH))
                .andExpect(status().isForbidden());

        verify(service, never()).getOrCreateDraft(anyLong());
    }

    @Test
    void openDraft_allowed_forHeadCoach() throws Exception {
        UniformRequest draft = requestForTeam(42L, 55L);
        when(service.getOrCreateDraft(55L)).thenReturn(draft);
        when(mapper.toResponse(draft)).thenReturn(stubDto(42L, 55L));

        mvc.perform(post("/api/coach/uniform-requests/teams/55/draft")
                        .principal(AUTH))
                .andExpect(status().isOk());

        verify(teamAuthHelper).requireHeadCoach(COACH_EMAIL, 55L);
        verify(service).getOrCreateDraft(55L);
    }

    // ─── get ──────────────────────────────────────────────────────

    @Test
    void get_denied_whenNotStaffOfOwningTeam() throws Exception {
        UniformRequest req = requestForTeam(42L, 55L);
        when(service.getById(42L)).thenReturn(req);
        doThrow(new AccessDeniedException("You are not a staff member of this team"))
                .when(teamAuthHelper).requireStaffMember(COACH_EMAIL, 55L);

        mvc.perform(get("/api/coach/uniform-requests/42")
                        .principal(AUTH))
                .andExpect(status().isForbidden());

        // Staff check resolves the team from the request — so the lookup is allowed,
        // but no DTO is returned to the caller.
        verify(mapper, never()).toResponse(any());
    }

    @Test
    void get_allowed_forStaffOfOwningTeam() throws Exception {
        UniformRequest req = requestForTeam(42L, 55L);
        when(service.getById(42L)).thenReturn(req);
        when(mapper.toResponse(req)).thenReturn(stubDto(42L, 55L));

        mvc.perform(get("/api/coach/uniform-requests/42")
                        .principal(AUTH))
                .andExpect(status().isOk());

        verify(teamAuthHelper).requireStaffMember(COACH_EMAIL, 55L);
    }

    // ─── update ───────────────────────────────────────────────────

    @Test
    void update_denied_whenNotHeadCoachOfOwningTeam() throws Exception {
        UniformRequest req = requestForTeam(42L, 55L);
        when(service.getById(42L)).thenReturn(req);
        doThrow(new AccessDeniedException("Only the Head Coach can perform this action"))
                .when(teamAuthHelper).requireHeadCoach(COACH_EMAIL, 55L);

        mvc.perform(put("/api/coach/uniform-requests/42")
                        .principal(AUTH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isForbidden());

        verify(service, never()).updateDraft(anyLong(), any());
    }

    @Test
    void update_allowed_forHeadCoachOfOwningTeam() throws Exception {
        UniformRequest req = requestForTeam(42L, 55L);
        when(service.getById(42L)).thenReturn(req);
        when(service.updateDraft(anyLong(), any())).thenReturn(req);
        when(mapper.toResponse(req)).thenReturn(stubDto(42L, 55L));

        mvc.perform(put("/api/coach/uniform-requests/42")
                        .principal(AUTH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isOk());

        verify(teamAuthHelper).requireHeadCoach(COACH_EMAIL, 55L);
        verify(service).updateDraft(anyLong(), any());
    }

    // ─── submit ───────────────────────────────────────────────────

    @Test
    void submit_denied_whenNotHeadCoachOfOwningTeam() throws Exception {
        UniformRequest req = requestForTeam(42L, 55L);
        when(service.getById(42L)).thenReturn(req);
        doThrow(new AccessDeniedException("Only the Head Coach can perform this action"))
                .when(teamAuthHelper).requireHeadCoach(COACH_EMAIL, 55L);

        mvc.perform(post("/api/coach/uniform-requests/42/submit")
                        .principal(AUTH))
                .andExpect(status().isForbidden());

        verify(service, never()).submit(anyLong(), anyLong());
    }

    @Test
    void submit_allowed_forHeadCoachOfOwningTeam() throws Exception {
        UniformRequest req = requestForTeam(42L, 55L);
        when(service.getById(42L)).thenReturn(req);
        User user = User.builder().id(10L).build();
        when(userService.findByEmail(COACH_EMAIL)).thenReturn(user);
        when(service.submit(42L, 10L)).thenReturn(req);
        when(mapper.toResponse(req)).thenReturn(stubDto(42L, 55L));

        mvc.perform(post("/api/coach/uniform-requests/42/submit")
                        .principal(AUTH))
                .andExpect(status().isOk());

        verify(teamAuthHelper).requireHeadCoach(COACH_EMAIL, 55L);
        verify(service).submit(42L, 10L);
    }
}
