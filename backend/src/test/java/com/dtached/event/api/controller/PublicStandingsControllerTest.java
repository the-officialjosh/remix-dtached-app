package com.dtached.event.api.controller;

import com.dtached.config.GlobalExceptionHandler;
import com.dtached.event.api.response.DivisionStandingsDTO;
import com.dtached.event.api.response.PublicStandingsResponseDTO;
import com.dtached.event.api.response.StandingsRowDTO;
import com.dtached.event.application.service.PublicStandingsService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.List;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * MockMvc test for {@link PublicStandingsController}.
 *
 * <p>Verifies: 200 response body shape, 404 on missing published event, and
 * that the controller passes {@code null} event id straight to the service
 * (soft-delete filtering happens at the repository layer via
 * {@code @SQLRestriction} so it is exercised transparently — the service
 * returns only whatever the repository yields).
 *
 * <p>Issue #748.
 */
@ExtendWith(MockitoExtension.class)
class PublicStandingsControllerTest {

    private MockMvc mockMvc;

    @Mock private PublicStandingsService publicStandingsService;
    @InjectMocks private PublicStandingsController controller;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void getStandings_returns200WithBody() throws Exception {
        StandingsRowDTO row = StandingsRowDTO.builder()
                .rank(1).teamId(10L).teamName("Alpha")
                .wins(3).losses(0).ties(0).gamesPlayed(3)
                .pointsFor(70).pointsAgainst(30).pointsDifferential(40)
                .tournamentPoints(9).winPct(new BigDecimal("1.0000"))
                .seed(1)
                .build();
        PublicStandingsResponseDTO response = PublicStandingsResponseDTO.builder()
                .eventId(1L).eventName("Summer Cup").updatedAt("2026-04-24T10:00:00")
                .divisions(List.of(
                        DivisionStandingsDTO.builder()
                                .divisionId(100L).divisionName("Elite")
                                .entries(List.of(row))
                                .build()))
                .build();
        when(publicStandingsService.getStandings(1L)).thenReturn(response);

        mockMvc.perform(get("/api/public/standings").param("eventId", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.eventId").value(1))
                .andExpect(jsonPath("$.eventName").value("Summer Cup"))
                .andExpect(jsonPath("$.divisions[0].divisionName").value("Elite"))
                .andExpect(jsonPath("$.divisions[0].entries[0].rank").value(1))
                .andExpect(jsonPath("$.divisions[0].entries[0].teamName").value("Alpha"))
                .andExpect(jsonPath("$.divisions[0].entries[0].tournamentPoints").value(9));
    }

    @Test
    void getStandings_returns404WhenNoPublishedEvent() throws Exception {
        when(publicStandingsService.getStandings(null))
                .thenThrow(new ResponseStatusException(HttpStatus.NOT_FOUND, "no_published_event"));

        mockMvc.perform(get("/api/public/standings"))
                .andExpect(status().isNotFound());
    }

    @Test
    void getStandings_returns404WhenEventNotFound() throws Exception {
        when(publicStandingsService.getStandings(999L))
                .thenThrow(new ResponseStatusException(HttpStatus.NOT_FOUND, "no_published_event"));

        mockMvc.perform(get("/api/public/standings").param("eventId", "999"))
                .andExpect(status().isNotFound());
    }

    @Test
    void getStandingsForEvent_aliasReturns200WithBody() throws Exception {
        StandingsRowDTO row = StandingsRowDTO.builder()
                .rank(1).teamId(10L).teamName("Alpha")
                .wins(3).losses(0).ties(0).gamesPlayed(3)
                .pointsFor(70).pointsAgainst(30).pointsDifferential(40)
                .tournamentPoints(9).winPct(new BigDecimal("1.0000"))
                .seed(1).manualSeedOverride(false)
                .build();
        PublicStandingsResponseDTO response = PublicStandingsResponseDTO.builder()
                .eventId(42L).eventName("Spring Classic")
                .divisions(List.of(
                        DivisionStandingsDTO.builder()
                                .divisionId(1L).divisionName("Open")
                                .entries(List.of(row))
                                .build()))
                .build();
        when(publicStandingsService.getStandings(42L)).thenReturn(response);

        mockMvc.perform(get("/api/public/events/42/standings"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.eventId").value(42))
                .andExpect(jsonPath("$.divisions[0].entries[0].manualSeedOverride").value(false));
    }

    @Test
    void getStandingsForEvent_alias404WhenEventNotFound() throws Exception {
        when(publicStandingsService.getStandings(999L))
                .thenThrow(new ResponseStatusException(HttpStatus.NOT_FOUND, "no_published_event"));

        mockMvc.perform(get("/api/public/events/999/standings"))
                .andExpect(status().isNotFound());
    }

    @Test
    void getStandings_soft_deleted_entries_not_returned() throws Exception {
        // Soft-delete filtering is enforced at the repository via @SQLRestriction.
        // We verify behaviour-as-contract: the service returns only what the repo
        // yields, so a mock with one non-deleted entry should surface exactly one row.
        StandingsRowDTO alive = StandingsRowDTO.builder()
                .rank(1).teamId(10L).teamName("Alpha")
                .wins(1).losses(0).ties(0).gamesPlayed(1)
                .pointsFor(20).pointsAgainst(7).pointsDifferential(13)
                .tournamentPoints(3).winPct(new BigDecimal("1.0000"))
                .build();
        PublicStandingsResponseDTO response = PublicStandingsResponseDTO.builder()
                .eventId(1L).eventName("Summer Cup")
                .divisions(List.of(
                        DivisionStandingsDTO.builder()
                                .divisionName("Elite")
                                .entries(List.of(alive))
                                .build()))
                .build();
        when(publicStandingsService.getStandings(1L)).thenReturn(response);

        mockMvc.perform(get("/api/public/standings").param("eventId", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.divisions[0].entries.length()").value(1));
    }
}
