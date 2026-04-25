package com.dtached.event.api.controller;

import com.dtached.event.api.response.PublicGameResponse;
import com.dtached.event.api.response.PublicScheduleResponse.ScheduleFieldRef;
import com.dtached.event.api.response.PublicScheduleResponse.ScheduleVenueRef;
import com.dtached.event.application.service.GameService;
import com.dtached.event.application.service.GameUpdateStreamService;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * MockMvc tests for the conditional-GET behaviour added in plan C.13 / #819.
 */
@ExtendWith(MockitoExtension.class)
class PublicGameControllerTest {

    private MockMvc mockMvc;

    @Mock private GameService gameService;
    @Mock private GameUpdateStreamService streamService;

    @InjectMocks private PublicGameController controller;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(controller).build();
    }

    @Test
    void getGame_returns200WithLastModified_whenNoIfModifiedSinceHeader() throws Exception {
        LocalDateTime updatedAt = LocalDateTime.of(2026, 6, 27, 14, 30, 0);
        PublicGameResponse game = PublicGameResponse.builder()
                .id(42L).homeScore(7).awayScore(0)
                .lastUpdatedAt(updatedAt).build();
        when(gameService.getPublicGame(42L)).thenReturn(game);

        mockMvc.perform(get("/api/public/games/42"))
                .andExpect(status().isOk())
                .andExpect(header().exists(HttpHeaders.LAST_MODIFIED))
                .andExpect(jsonPath("$.id").value(42));
    }

    @Test
    void getGame_returns304_whenIfModifiedSinceMatches() throws Exception {
        LocalDateTime updatedAt = LocalDateTime.of(2026, 6, 27, 14, 30, 0);
        PublicGameResponse game = PublicGameResponse.builder()
                .id(42L).homeScore(7).awayScore(0)
                .lastUpdatedAt(updatedAt).build();
        when(gameService.getPublicGame(42L)).thenReturn(game);

        String httpDate = DateTimeFormatter.RFC_1123_DATE_TIME.format(
                ZonedDateTime.of(updatedAt, ZoneOffset.UTC));

        mockMvc.perform(get("/api/public/games/42")
                        .header(HttpHeaders.IF_MODIFIED_SINCE, httpDate))
                .andExpect(status().isNotModified());
    }

    @Test
    void getGame_serializesFieldDetail_whenPresent() throws Exception {
        // A.8 follow-up (#918) — game-detail wire now carries a structured
        // fieldDetail summary with field condition, weather, and parent venue
        // (incl. amenities map).
        ScheduleVenueRef venue = ScheduleVenueRef.builder()
                .id(900L)
                .name("North Complex")
                .location("123 Sportsplex Ave")
                .capacity(2500)
                .amenities(Map.of("parking", true, "lights", true))
                .build();
        ScheduleFieldRef fieldDetail = ScheduleFieldRef.builder()
                .id(200L)
                .name("North A")
                .fieldNumber(1)
                .condition("GOOD")
                .weatherTempCelsius(24)
                .weatherHumidityPct(65)
                .venue(venue)
                .build();
        PublicGameResponse game = PublicGameResponse.builder()
                .id(42L).homeScore(7).awayScore(0)
                .lastUpdatedAt(LocalDateTime.of(2026, 6, 27, 14, 30, 0))
                .fieldDetail(fieldDetail)
                .build();
        when(gameService.getPublicGame(42L)).thenReturn(game);

        mockMvc.perform(get("/api/public/games/42"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fieldDetail.name").value("North A"))
                .andExpect(jsonPath("$.fieldDetail.condition").value("GOOD"))
                .andExpect(jsonPath("$.fieldDetail.weatherTempCelsius").value(24))
                .andExpect(jsonPath("$.fieldDetail.weatherHumidityPct").value(65))
                .andExpect(jsonPath("$.fieldDetail.venue.name").value("North Complex"))
                .andExpect(jsonPath("$.fieldDetail.venue.amenities.parking").value(true));
    }

    @Test
    void getGame_omitsFieldDetail_whenNull() throws Exception {
        // JsonInclude(NON_NULL) — wire stays unchanged for legacy free-form
        // field rows that don't have a Field FK or venue link.
        PublicGameResponse game = PublicGameResponse.builder()
                .id(42L).homeScore(7).awayScore(0)
                .field("Side Pitch")
                .lastUpdatedAt(LocalDateTime.of(2026, 6, 27, 14, 30, 0))
                .build();
        when(gameService.getPublicGame(42L)).thenReturn(game);

        mockMvc.perform(get("/api/public/games/42"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.field").value("Side Pitch"))
                .andExpect(jsonPath("$.fieldDetail").doesNotExist());
    }

    @Test
    void getGame_returns200_whenIfModifiedSinceIsOlderThanLastUpdated() throws Exception {
        LocalDateTime updatedAt = LocalDateTime.of(2026, 6, 27, 14, 30, 0);
        PublicGameResponse game = PublicGameResponse.builder()
                .id(42L).homeScore(14).awayScore(7)
                .lastUpdatedAt(updatedAt).build();
        when(gameService.getPublicGame(42L)).thenReturn(game);

        String oldDate = DateTimeFormatter.RFC_1123_DATE_TIME.format(
                ZonedDateTime.of(updatedAt.minusMinutes(1), ZoneOffset.UTC));

        mockMvc.perform(get("/api/public/games/42")
                        .header(HttpHeaders.IF_MODIFIED_SINCE, oldDate))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.homeScore").value(14));
    }
}
