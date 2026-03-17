package com.dtached.dtached.controller;

import com.dtached.dtached.dto.PlayerDTO;
import com.dtached.dtached.dto.PlayerRegistrationRequest;
import com.dtached.dtached.dto.PlayerSummaryDTO;
import com.dtached.dtached.service.PlayerService;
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

@ExtendWith(MockitoExtension.class)
class PlayerControllerTest {

    private MockMvc mockMvc;
    private final ObjectMapper objectMapper = new ObjectMapper();
    private static final UsernamePasswordAuthenticationToken AUTH =
            new UsernamePasswordAuthenticationToken("player@test.com", null, List.of());

    @Mock private PlayerService playerService;
    @InjectMocks private PlayerController controller;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(controller).build();
    }

    @Test
    void registerPlayer_shouldReturn201() throws Exception {
        PlayerDTO dto = PlayerDTO.builder().id(1L).name("John Doe").build();
        when(playerService.registerPlayer(eq("player@test.com"), any(PlayerRegistrationRequest.class))).thenReturn(dto);

        mockMvc.perform(post("/api/players/register")
                        .principal(AUTH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"firstName\":\"John\",\"lastName\":\"Doe\",\"position\":\"QB\",\"dob\":\"2000-01-01\",\"gender\":\"M\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("John Doe"));
    }

    @Test
    void getMyPlayer_shouldReturn200() throws Exception {
        PlayerDTO dto = PlayerDTO.builder().id(1L).name("John Doe").build();
        when(playerService.getMyPlayer("player@test.com")).thenReturn(dto);

        mockMvc.perform(get("/api/players/me").principal(AUTH))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("John Doe"));
    }

    @Test
    void getPlayerByTag_shouldReturn200() throws Exception {
        PlayerDTO dto = PlayerDTO.builder().id(1L).name("John Doe").build();
        when(playerService.getPlayerByTag("ABC123")).thenReturn(dto);

        mockMvc.perform(get("/api/players/by-tag/ABC123"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("John Doe"));
    }

    @Test
    void getFreeAgents_shouldReturn200() throws Exception {
        PlayerSummaryDTO player = PlayerSummaryDTO.builder().id(1L).firstName("Jane").build();
        when(playerService.getFreeAgents(null, false)).thenReturn(List.of(player));

        mockMvc.perform(get("/api/players/free-agents"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].firstName").value("Jane"));
    }

    @Test
    void getFreeAgents_withPosition_shouldReturn200() throws Exception {
        when(playerService.getFreeAgents("QB", false)).thenReturn(List.of());

        mockMvc.perform(get("/api/players/free-agents").param("position", "QB"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray());
    }

    @Test
    void verifyPlayer_shouldReturn200() throws Exception {
        mockMvc.perform(post("/api/players/verify")
                        .principal(AUTH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"playerId\":5}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Player verified"));
        verify(playerService).verifyPlayer("player@test.com", 5L);
    }

    @Test
    void toggleFreeAgent_shouldReturn200() throws Exception {
        when(playerService.toggleFreeAgentVisibility("player@test.com")).thenReturn(true);

        mockMvc.perform(put("/api/players/me/free-agent").principal(AUTH))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.openToOffers").value(true))
                .andExpect(jsonPath("$.message").value("Now visible on the market"));
    }
}
