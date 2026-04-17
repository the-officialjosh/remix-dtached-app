package com.dtached.controller;

import com.dtached.model.Player;
import com.dtached.model.TeamDivision;
import com.dtached.model.TeamStaff;
import com.dtached.model.User;
import com.dtached.repository.PlayerCardRepository;
import com.dtached.repository.PlayerRepository;
import com.dtached.repository.TeamStaffRepository;
import com.dtached.repository.UserRepository;
import com.dtached.service.MembershipService;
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
import java.util.Map;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Status-code regression tests for MembershipController — pinning the 201/204
 * codes introduced in PR #457.
 */
@ExtendWith(MockitoExtension.class)
class MembershipControllerTest {

    private MockMvc mockMvc;
    private final ObjectMapper objectMapper = new ObjectMapper();
    private static final UsernamePasswordAuthenticationToken AUTH =
            new UsernamePasswordAuthenticationToken("coach@test.com", null, List.of());

    @Mock private MembershipService membershipService;
    @Mock private UserRepository userRepository;
    @Mock private TeamStaffRepository teamStaffRepository;
    @Mock private PlayerRepository playerRepository;
    @Mock private PlayerCardRepository playerCardRepository;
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
        when(userRepository.findByEmail("coach@test.com")).thenReturn(Optional.of(coachUser));
        Player player = new Player();
        player.setId(5L);
        player.setMembershipStatus("PENDING");
        when(membershipService.joinTeamAsPlayer(eq(10L), eq(1L), anyList())).thenReturn(player);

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
        when(userRepository.findByEmail("coach@test.com")).thenReturn(Optional.of(coachUser));
        TeamStaff staff = new TeamStaff();
        staff.setId(7L);
        staff.setStatus("PENDING");
        when(membershipService.joinTeamAsCoach(eq(10L), eq(2L), any(), anyList())).thenReturn(staff);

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
        when(membershipService.createDivision(eq(1L), eq("Senior"), isNull())).thenReturn(div);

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
        when(userRepository.findByEmail("coach@test.com")).thenReturn(Optional.of(coachUser));
        doNothing().when(membershipService).deleteDivision(1L, 3L, 10L);

        mockMvc.perform(delete("/api/teams/1/divisions/3").principal(AUTH))
                .andExpect(status().isNoContent());

        verify(membershipService).deleteDivision(1L, 3L, 10L);
    }
}
