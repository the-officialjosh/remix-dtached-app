package com.dtached.admin.api.controller;

import com.dtached.event.api.response.GameDTO;
import com.dtached.admin.application.service.AdminGameService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@ExtendWith(MockitoExtension.class)
class AdminGameControllerTest {

    private MockMvc mockMvc;
    private final ObjectMapper objectMapper = new ObjectMapper();

    @Mock private AdminGameService adminGameService;
    @InjectMocks private AdminGameController controller;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(controller).build();
    }

    @Test
    void getAllGames_shouldReturn200() throws Exception {
        GameDTO game = GameDTO.builder().id(1L).homeTeam("Lions").awayTeam("Eagles").build();
        when(adminGameService.getAllGames()).thenReturn(List.of(game));

        mockMvc.perform(get("/api/admin/games"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].homeTeam").value("Lions"));
    }

    @Test
    void createGame_shouldReturn201() throws Exception {
        GameDTO input = GameDTO.builder().homeTeam("Lions").awayTeam("Eagles").build();
        GameDTO saved = GameDTO.builder().id(1L).homeTeam("Lions").awayTeam("Eagles").build();
        when(adminGameService.createOrUpdateGame(any(GameDTO.class))).thenReturn(saved);

        mockMvc.perform(post("/api/admin/games")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(input)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(1));
    }

}
