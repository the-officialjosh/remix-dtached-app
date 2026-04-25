package com.dtached.event.api.controller;

import com.dtached.config.GlobalExceptionHandler;
import com.dtached.event.api.response.PublicEventResponse;
import com.dtached.event.application.service.PublicEventService;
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

import java.util.List;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * D.14 (#850) — MockMvc tests for {@link PublicEventController}.
 *
 * <p>Verifies:
 * <ul>
 *   <li>200 with event body when event is PUBLISHED.</li>
 *   <li>404 with {@code message=not_published} when event status is DRAFT.</li>
 *   <li>404 with a different message when the event slug is unknown.</li>
 * </ul>
 */
@ExtendWith(MockitoExtension.class)
class PublicEventControllerTest {

    private MockMvc mockMvc;

    @Mock
    private PublicEventService publicEventService;

    @InjectMocks
    private PublicEventController controller;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void getBySlug_returns200WithBody() throws Exception {
        PublicEventResponse response = PublicEventResponse.builder()
                .id(1L)
                .slug("summer-cup-2026")
                .name("Summer Cup 2026")
                .status("PUBLISHED")
                .schedule(List.of())
                .standings(List.of())
                .teams(List.of())
                .media(List.of())
                .build();
        when(publicEventService.getBySlug("summer-cup-2026")).thenReturn(response);

        mockMvc.perform(get("/api/public/events/summer-cup-2026"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.slug").value("summer-cup-2026"))
                .andExpect(jsonPath("$.name").value("Summer Cup 2026"));
    }

    @Test
    void getBySlug_returns404WithNotPublishedMessage_whenEventIsDraft() throws Exception {
        // D.14: PublicEventService throws 404 with reason "not_published" for DRAFT events.
        when(publicEventService.getBySlug("draft-event"))
                .thenThrow(new ResponseStatusException(HttpStatus.NOT_FOUND, "not_published"));

        mockMvc.perform(get("/api/public/events/draft-event"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("not_published"));
    }

    @Test
    void getBySlug_returns404_whenEventSlugIsUnknown() throws Exception {
        when(publicEventService.getBySlug("no-such-event"))
                .thenThrow(new ResponseStatusException(HttpStatus.NOT_FOUND, "event not found"));

        mockMvc.perform(get("/api/public/events/no-such-event"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("event not found"));
    }
}
