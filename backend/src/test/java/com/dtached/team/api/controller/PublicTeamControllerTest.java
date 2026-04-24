package com.dtached.team.api.controller;

import com.dtached.config.GlobalExceptionHandler;
import com.dtached.team.api.response.PublicTeamResponse;
import com.dtached.team.application.service.PublicTeamService;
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
 * D.14 (#850) — MockMvc tests for {@link PublicTeamController}.
 *
 * <p>Verifies:
 * <ul>
 *   <li>200 with team body when team is APPROVED.</li>
 *   <li>404 with {@code message=not_published} when team status is PENDING.</li>
 *   <li>404 with a different message when the team slug is unknown.</li>
 * </ul>
 */
@ExtendWith(MockitoExtension.class)
class PublicTeamControllerTest {

    private MockMvc mockMvc;

    @Mock
    private PublicTeamService publicTeamService;

    @InjectMocks
    private PublicTeamController controller;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void getBySlug_returns200WithBody() throws Exception {
        PublicTeamResponse response = PublicTeamResponse.builder()
                .id(1L)
                .slug("maple-hawks")
                .name("Maple Hawks")
                .gp(0).wins(0).losses(0).ties(0).pts(0).pf(0).pa(0).pd(0)
                .roster(List.of())
                .upcomingGames(List.of())
                .pastGames(List.of())
                .media(List.of())
                .build();
        when(publicTeamService.getBySlug("maple-hawks")).thenReturn(response);

        mockMvc.perform(get("/api/public/teams/maple-hawks"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.slug").value("maple-hawks"))
                .andExpect(jsonPath("$.name").value("Maple Hawks"));
    }

    @Test
    void getBySlug_returns404WithNotPublishedMessage_whenTeamIsPending() throws Exception {
        // D.14: PublicTeamService throws 404 with reason "not_published" for non-APPROVED teams.
        when(publicTeamService.getBySlug("pending-team"))
                .thenThrow(new ResponseStatusException(HttpStatus.NOT_FOUND, "not_published"));

        mockMvc.perform(get("/api/public/teams/pending-team"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("not_published"));
    }

    @Test
    void getBySlug_returns404_whenTeamSlugIsUnknown() throws Exception {
        when(publicTeamService.getBySlug("no-such-team"))
                .thenThrow(new ResponseStatusException(HttpStatus.NOT_FOUND, "team not found"));

        mockMvc.perform(get("/api/public/teams/no-such-team"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("team not found"));
    }
}
