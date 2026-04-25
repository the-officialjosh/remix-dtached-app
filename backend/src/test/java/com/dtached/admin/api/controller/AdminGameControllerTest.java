package com.dtached.admin.api.controller;

import com.dtached.admin.api.request.AdminGamePatchRequest;
import com.dtached.admin.api.response.AdminGameDetailResponse;
import com.dtached.admin.api.response.AdminGameStatusHistoryEntry;
import com.dtached.admin.application.service.AdminGameService;
import com.dtached.auth.application.service.UserService;
import com.dtached.auth.domain.entity.User;
import com.dtached.event.api.request.StaffGameScoreRequest;
import com.dtached.event.api.response.GameDTO;
import com.dtached.event.api.response.PublicGameResponse;
import com.dtached.event.application.service.GameScoreService;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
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
class AdminGameControllerTest {

    private MockMvc mockMvc;
    private final ObjectMapper objectMapper = new ObjectMapper().registerModule(new JavaTimeModule());

    @Mock private AdminGameService adminGameService;
    @Mock private GameScoreService gameScoreService;
    @Mock private UserService userService;
    @InjectMocks private AdminGameController controller;

    private static final UsernamePasswordAuthenticationToken ADMIN_AUTH =
            new UsernamePasswordAuthenticationToken("admin@example.com", null, List.of());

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

    @Test
    void overrideScore_shouldReturn200AndDelegateToService() throws Exception {
        User admin = new User();
        admin.setId(99L);
        admin.setEmail("admin@example.com");
        when(userService.findByEmail("admin@example.com")).thenReturn(admin);

        StaffGameScoreRequest req = StaffGameScoreRequest.builder()
                .homeScore(21).awayScore(14).status("FINAL").build();
        PublicGameResponse stub = PublicGameResponse.builder()
                .id(5L).homeScore(21).awayScore(14).status("FINAL").build();
        when(gameScoreService.applyOverride(eq(5L), any(StaffGameScoreRequest.class), eq(99L), eq("fixing typo")))
                .thenReturn(stub);

        mockMvc.perform(post("/api/admin/games/5/score")
                        .principal(ADMIN_AUTH)
                        .param("reason", "fixing typo")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(5))
                .andExpect(jsonPath("$.homeScore").value(21))
                .andExpect(jsonPath("$.status").value("FINAL"));

        verify(gameScoreService).applyOverride(eq(5L), any(StaffGameScoreRequest.class), eq(99L), eq("fixing typo"));
    }

    @Test
    void overrideScore_missingReasonParam_defaultsToEmptyString() throws Exception {
        User admin = new User();
        admin.setId(99L);
        admin.setEmail("admin@example.com");
        when(userService.findByEmail("admin@example.com")).thenReturn(admin);

        StaffGameScoreRequest req = StaffGameScoreRequest.builder()
                .homeScore(1).awayScore(1).build();
        when(gameScoreService.applyOverride(eq(5L), any(StaffGameScoreRequest.class), eq(99L), eq("")))
                .thenReturn(PublicGameResponse.builder().id(5L).build());

        mockMvc.perform(post("/api/admin/games/5/score")
                        .principal(ADMIN_AUTH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk());

        verify(gameScoreService).applyOverride(eq(5L), any(StaffGameScoreRequest.class), eq(99L), eq(""));
    }

    @Test
    void getGameDetail_shouldReturn200WithAdminFields() throws Exception {
        AdminGameDetailResponse detail = AdminGameDetailResponse.builder()
                .id(7L).homeTeam("Lions").awayTeam("Eagles")
                .status("FINAL").homeScore(28).awayScore(21)
                .notes("audit pending")
                .isForfeit(false)
                .statusHistory(java.util.List.of(AdminGameStatusHistoryEntry.builder()
                        .id(1L).from("LIVE").to("FINAL")
                        .changedByUserId(9L).changedByName("Taylor Kim")
                        .reason("time expired")
                        .build()))
                .build();
        when(adminGameService.getGameDetail(7L)).thenReturn(detail);

        mockMvc.perform(get("/api/admin/games/7"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(7))
                .andExpect(jsonPath("$.notes").value("audit pending"))
                .andExpect(jsonPath("$.statusHistory[0].changedByUserId").value(9))
                .andExpect(jsonPath("$.statusHistory[0].changedByName").value("Taylor Kim"))
                .andExpect(jsonPath("$.statusHistory[0].reason").value("time expired"));
    }

    @Test
    void patchGame_validRequest_returns200() throws Exception {
        User admin = new User();
        admin.setId(42L);
        admin.setEmail("admin@example.com");
        when(userService.findByEmail("admin@example.com")).thenReturn(admin);

        AdminGamePatchRequest req = AdminGamePatchRequest.builder()
                .roundLabel("Semifinal A").gameNumber(2).notes("updated").build();
        AdminGameDetailResponse response = AdminGameDetailResponse.builder()
                .id(5L).roundLabel("Semifinal A").gameNumber(2).notes("updated").build();

        when(adminGameService.patchGame(eq(5L), any(AdminGamePatchRequest.class), eq(42L)))
                .thenReturn(response);

        mockMvc.perform(patch("/api/admin/games/5")
                        .principal(ADMIN_AUTH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(5))
                .andExpect(jsonPath("$.roundLabel").value("Semifinal A"))
                .andExpect(jsonPath("$.gameNumber").value(2));
    }

    @Test
    void patchGame_scheduleConflict_returns409() throws Exception {
        User admin = new User();
        admin.setId(42L);
        admin.setEmail("admin@example.com");
        when(userService.findByEmail("admin@example.com")).thenReturn(admin);

        AdminGamePatchRequest req = AdminGamePatchRequest.builder()
                .startTime(LocalDateTime.of(2026, 6, 27, 11, 0)).build();

        when(adminGameService.patchGame(eq(5L), any(AdminGamePatchRequest.class), eq(42L)))
                .thenThrow(new ResponseStatusException(HttpStatus.CONFLICT,
                        "Schedule conflict: overlap with game #77"));

        mockMvc.perform(patch("/api/admin/games/5")
                        .principal(ADMIN_AUTH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isConflict());
    }

    @Test
    void patchGame_invalidBody_returns400() throws Exception {
        mockMvc.perform(patch("/api/admin/games/5")
                        .principal(ADMIN_AUTH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{not-json"))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(adminGameService);
    }

    @Test
    void overrideScore_validationFailure_returns400() throws Exception {
        // homeScore is @NotNull — missing it should trip bean validation.
        String badBody = "{\"awayScore\":7}";

        mockMvc.perform(post("/api/admin/games/5/score")
                        .principal(ADMIN_AUTH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(badBody))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(gameScoreService);
    }
}
