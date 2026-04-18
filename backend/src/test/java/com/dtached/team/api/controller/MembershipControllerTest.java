package com.dtached.team.api.controller;

import com.dtached.player.domain.entity.Player;
import com.dtached.team.domain.entity.TeamDivision;
import com.dtached.team.domain.entity.TeamStaff;
import com.dtached.auth.domain.entity.User;
import com.dtached.team.application.service.CoachMembershipService;
import com.dtached.team.application.service.PlayerMembershipService;
import com.dtached.team.application.service.TeamDivisionAssignmentService;
import com.dtached.auth.application.service.UserService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Status-code regression tests for MembershipController — pinning the 201/204
 * codes introduced in PR #457.
 *
 * <p>Updated in #529 to stub the split services
 * (PlayerMembershipService / CoachMembershipService / TeamDivisionAssignmentService)
 * and to resolve users via {@link UserService#findByEmail}.
 */
@ExtendWith(MockitoExtension.class)
class MembershipControllerTest {

    private MockMvc mockMvc;
    private final ObjectMapper objectMapper = new ObjectMapper();
    private static final UsernamePasswordAuthenticationToken AUTH =
            new UsernamePasswordAuthenticationToken("coach@test.com", null, List.of());

    @Mock private UserService userService;
    @Mock private PlayerMembershipService playerMembershipService;
    @Mock private CoachMembershipService coachMembershipService;
    @Mock private TeamDivisionAssignmentService teamDivisionAssignmentService;
    @InjectMocks private MembershipController controller;

    private User coachUser;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(new com.dtached.config.GlobalExceptionHandler())
                .build();
        coachUser = User.builder().id(10L).email("coach@test.com").build();
    }

    // ── joinAsPlayer → 201 CREATED ──

    @Test
    void joinAsPlayer_shouldReturn201() throws Exception {
        when(userService.findByEmail("coach@test.com")).thenReturn(coachUser);
        Player player = new Player();
        player.setId(5L);
        player.setMembershipStatus("PENDING");
        when(playerMembershipService.joinTeamAsPlayer(eq(10L), eq(1L), anyList())).thenReturn(player);

        mockMvc.perform(post("/api/membership/player/join")
                        .principal(AUTH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"teamId\":1}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.playerId").value(5));
    }

    // ── joinAsCoach → 201 CREATED ──

    @Test
    void joinAsCoach_shouldReturn201() throws Exception {
        when(userService.findByEmail("coach@test.com")).thenReturn(coachUser);
        TeamStaff staff = new TeamStaff();
        staff.setId(7L);
        staff.setStatus("PENDING");
        when(coachMembershipService.joinTeamAsCoach(eq(10L), eq(2L), any(), anyList())).thenReturn(staff);

        mockMvc.perform(post("/api/membership/coach/join")
                        .principal(AUTH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"teamId\":2}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.teamStaffId").value(7));
    }

    // ── createDivision → 201 CREATED ──

    @Test
    void createDivision_shouldReturn201() throws Exception {
        TeamDivision div = new TeamDivision();
        div.setId(3L);
        div.setName("Senior");
        div.setPlayerInviteCode("PINV");
        div.setCoachInviteCode("CINV");
        div.setStatus("ACTIVE");
        when(teamDivisionAssignmentService.createDivision(eq(1L), eq("Senior"), isNull())).thenReturn(div);

        mockMvc.perform(post("/api/teams/1/divisions")
                        .principal(AUTH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Senior\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(3));
    }

    // ── deleteDivision → 204 NO_CONTENT ──

    @Test
    void deleteDivision_shouldReturn204() throws Exception {
        when(userService.findByEmail("coach@test.com")).thenReturn(coachUser);
        doNothing().when(teamDivisionAssignmentService).deleteDivision(1L, 3L, 10L);

        mockMvc.perform(delete("/api/teams/1/divisions/3").principal(AUTH))
                .andExpect(status().isNoContent());

        verify(teamDivisionAssignmentService).deleteDivision(1L, 3L, 10L);
    }
}
