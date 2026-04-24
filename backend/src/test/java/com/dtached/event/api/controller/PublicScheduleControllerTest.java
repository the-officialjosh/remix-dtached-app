package com.dtached.event.api.controller;

import com.dtached.config.GlobalExceptionHandler;
import com.dtached.event.api.response.PublicScheduleResponse;
import com.dtached.event.api.response.PublicScheduleResponse.PublicScheduleGame;
import com.dtached.event.api.response.PublicScheduleResponse.ScheduleDay;
import com.dtached.event.api.response.PublicScheduleResponse.ScheduleDivisionRef;
import com.dtached.event.api.response.PublicScheduleResponse.ScheduleFieldRef;
import com.dtached.event.api.response.PublicScheduleResponse.ScheduleTeamRef;
import com.dtached.event.application.service.PublicScheduleService;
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

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * MockMvc test for {@link PublicScheduleController}. Verifies the 200 body
 * shape and 404 when the event is missing. Issue #726 — Tournament v2 A.4.
 */
@ExtendWith(MockitoExtension.class)
class PublicScheduleControllerTest {

    private MockMvc mockMvc;

    @Mock private PublicScheduleService publicScheduleService;
    @InjectMocks private PublicScheduleController controller;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void getSchedule_returns200WithGroupedBody() throws Exception {
        PublicScheduleGame g = PublicScheduleGame.builder()
                .id(1L)
                .startTime(LocalDateTime.of(2026, 6, 27, 9, 0))
                .status("SCHEDULED")
                .homeScore(0).awayScore(0)
                .homeTeam(ScheduleTeamRef.builder().id(10L).name("Alpha").build())
                .awayTeam(ScheduleTeamRef.builder().id(11L).name("Bravo").build())
                .field(ScheduleFieldRef.builder().id(100L).name("Field A").build())
                .division(ScheduleDivisionRef.builder().id(500L).name("Elite").build())
                .build();
        PublicScheduleResponse response = PublicScheduleResponse.builder()
                .eventId(1L)
                .eventName("Summer Cup")
                .days(List.of(ScheduleDay.builder()
                        .date(LocalDate.of(2026, 6, 27))
                        .games(List.of(g))
                        .build()))
                .build();
        when(publicScheduleService.getSchedule(1L)).thenReturn(response);

        mockMvc.perform(get("/api/public/events/1/schedule"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.eventId").value(1))
                .andExpect(jsonPath("$.eventName").value("Summer Cup"))
                .andExpect(jsonPath("$.days[0].games[0].id").value(1))
                .andExpect(jsonPath("$.days[0].games[0].homeTeam.name").value("Alpha"))
                .andExpect(jsonPath("$.days[0].games[0].awayTeam.name").value("Bravo"))
                .andExpect(jsonPath("$.days[0].games[0].field.name").value("Field A"))
                .andExpect(jsonPath("$.days[0].games[0].division.name").value("Elite"));
    }

    @Test
    void getSchedule_returns404WhenEventMissing() throws Exception {
        when(publicScheduleService.getSchedule(999L))
                .thenThrow(new ResponseStatusException(HttpStatus.NOT_FOUND, "event_not_found"));

        mockMvc.perform(get("/api/public/events/999/schedule"))
                .andExpect(status().isNotFound());
    }
}
