package com.dtached.controller;

import com.dtached.model.Player;
import com.dtached.model.Team;
import com.dtached.model.TeamRequest;
import com.dtached.model.User;
import com.dtached.repository.PlayerRepository;
import com.dtached.repository.UserRepository;
import com.dtached.service.TransferService;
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
 * Status-code regression tests for TransferController — pinning the 201 code
 * introduced in PR #457.
 */
@ExtendWith(MockitoExtension.class)
class TransferControllerTest {

    private MockMvc mockMvc;
    private final ObjectMapper objectMapper = new ObjectMapper();
    private static final UsernamePasswordAuthenticationToken AUTH =
            new UsernamePasswordAuthenticationToken("player@test.com", null, List.of());

    @Mock private TransferService transferService;
    @Mock private UserRepository userRepository;
    @Mock private PlayerRepository playerRepository;
    @InjectMocks private TransferController controller;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(new com.dtached.config.GlobalExceptionHandler())
                .build();
    }

    // ── POST /api/transfers → 201 CREATED ──

    @Test
    void requestTransfer_shouldReturn201() throws Exception {
        User user = User.builder().id(1L).email("player@test.com").build();
        Player player = new Player();
        player.setId(5L);

        Team targetTeam = new Team();
        targetTeam.setName("Eagles");

        TeamRequest teamRequest = new TeamRequest();
        teamRequest.setId(42L);
        teamRequest.setTeam(targetTeam);

        when(userRepository.findByEmail("player@test.com")).thenReturn(Optional.of(user));
        when(playerRepository.findFirstByUserId(1L)).thenReturn(Optional.of(player));
        when(transferService.requestTransfer(5L, "EAGL-1234")).thenReturn(teamRequest);

        mockMvc.perform(post("/api/transfers")
                        .principal(AUTH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("teamTag", "EAGL-1234"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(42))
                .andExpect(jsonPath("$.targetTeam").value("Eagles"));
    }

    // ── POST /api/transfers with missing teamTag → 400 BAD_REQUEST ──

    @Test
    void requestTransfer_missingTeamTag_shouldReturn400() throws Exception {
        mockMvc.perform(post("/api/transfers")
                        .principal(AUTH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest());
    }
}
