package com.dtached.admin.api.controller;

import com.dtached.admin.api.request.BulkScheduleRequest;
import com.dtached.admin.api.request.ScheduleSlotInput;
import com.dtached.admin.api.response.BulkScheduleResponse;
import com.dtached.admin.api.response.ScheduleConflictDTO;
import com.dtached.admin.application.service.AdminScheduleService;
import com.dtached.event.api.response.GameDTO;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.http.converter.json.MappingJackson2HttpMessageConverter;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.MethodArgumentNotValidException;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@ExtendWith(MockitoExtension.class)
class AdminScheduleControllerTest {

    private MockMvc mockMvc;
    private final ObjectMapper objectMapper = new ObjectMapper();

    @Mock private AdminScheduleService adminScheduleService;
    @InjectMocks private AdminScheduleController controller;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setMessageConverters(new MappingJackson2HttpMessageConverter(objectMapper))
                .setControllerAdvice(new TestBadRequestAdvice())
                .build();
    }

    @Test
    void getConflicts_returns200WithList() throws Exception {
        ScheduleConflictDTO dto = ScheduleConflictDTO.builder()
                .gameAId(1L).gameBId(2L).fieldId(10L)
                .overlapStart("2026-05-01T10:30")
                .overlapEnd("2026-05-01T11:00")
                .build();
        when(adminScheduleService.getConflictsForEvent(100L)).thenReturn(List.of(dto));

        mockMvc.perform(get("/api/admin/schedule/conflicts").param("eventId", "100"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].gameAId").value(1))
                .andExpect(jsonPath("$[0].gameBId").value(2))
                .andExpect(jsonPath("$[0].fieldId").value(10));
    }

    @Test
    void bulkSchedule_returns200MixedCreateUpdate() throws Exception {
        BulkScheduleRequest req = BulkScheduleRequest.builder()
                .eventId(100L)
                .defaultDurationMinutes(60)
                .games(List.of(
                        ScheduleSlotInput.builder()
                                .fieldId(1L).startTime("2026-05-01T10:00")
                                .homeTeamId(1L).awayTeamId(2L).build(),
                        ScheduleSlotInput.builder()
                                .gameId(50L).fieldId(1L).startTime("2026-05-01T11:00")
                                .homeTeamId(3L).awayTeamId(4L).build()
                ))
                .build();

        GameDTO created = GameDTO.builder().id(51L).homeTeam("Alpha").awayTeam("Bravo").build();
        GameDTO updated = GameDTO.builder().id(50L).homeTeam("Charlie").awayTeam("Delta").build();
        BulkScheduleResponse resp = BulkScheduleResponse.builder()
                .created(List.of(created))
                .updated(List.of(updated))
                .results(List.of(
                        BulkScheduleResponse.SlotResult.builder()
                                .slotIndex(0).gameId(51L)
                                .action(BulkScheduleResponse.Action.CREATED).build(),
                        BulkScheduleResponse.SlotResult.builder()
                                .slotIndex(1).gameId(50L)
                                .action(BulkScheduleResponse.Action.UPDATED).build()
                ))
                .conflicts(List.of())
                .build();
        when(adminScheduleService.bulkSchedule(any(BulkScheduleRequest.class))).thenReturn(resp);

        mockMvc.perform(post("/api/admin/schedule/bulk")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.created[0].id").value(51))
                .andExpect(jsonPath("$.updated[0].id").value(50))
                .andExpect(jsonPath("$.results[0].slotIndex").value(0))
                .andExpect(jsonPath("$.results[0].gameId").value(51))
                .andExpect(jsonPath("$.results[0].action").value("CREATED"))
                .andExpect(jsonPath("$.results[1].slotIndex").value(1))
                .andExpect(jsonPath("$.results[1].gameId").value(50))
                .andExpect(jsonPath("$.results[1].action").value("UPDATED"))
                .andExpect(jsonPath("$.conflicts").isArray());
    }

    @Test
    void bulkSchedule_returns400OnMissingEventId() throws Exception {
        // games list present but eventId missing → @NotNull triggers 400
        String badJson = "{\"games\":[{\"fieldId\":1,\"startTime\":\"2026-05-01T10:00\",\"homeTeamId\":1,\"awayTeamId\":2}]}";

        mockMvc.perform(post("/api/admin/schedule/bulk")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(badJson))
                .andExpect(status().isBadRequest());
    }

    /** Converts validation failures to 400 so MockMvc tests don't see 500s. */
    @org.springframework.web.bind.annotation.ControllerAdvice
    static class TestBadRequestAdvice {
        @org.springframework.web.bind.annotation.ExceptionHandler(MethodArgumentNotValidException.class)
        public org.springframework.http.ResponseEntity<String> handle(MethodArgumentNotValidException ex) {
            return org.springframework.http.ResponseEntity.badRequest().body(ex.getMessage());
        }
    }
}
