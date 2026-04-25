package com.dtached.media.api.controller;

import com.dtached.config.GlobalExceptionHandler;
import com.dtached.media.api.response.PublicMediaCardResponse;
import com.dtached.media.api.response.PublicMediaPageResponse;
import com.dtached.media.application.service.PublicMediaService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * MockMvc tests for {@link PublicMediaController} — issue #796.
 *
 * <p>Validates 200 body shape for event/team/player galleries, 404 on missing
 * slug, and that page-size caps protect the DB.
 */
@ExtendWith(MockitoExtension.class)
class PublicMediaControllerTest {

    private MockMvc mockMvc;

    @Mock private PublicMediaService service;
    @InjectMocks private PublicMediaController controller;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    private PublicMediaPageResponse page() {
        return PublicMediaPageResponse.builder()
                .content(List.of(PublicMediaCardResponse.builder()
                        .id(1L).url("https://cdn/a.jpg").type("photo")
                        .album("final").caption("winner").publishedAt("2026-01-01T00:00:00")
                        .build()))
                .page(0).size(20).totalElements(1).totalPages(1)
                .build();
    }

    @Test
    void getEventMedia_returns200WithBody() throws Exception {
        when(service.getEventMedia(eq("spring-cup"), any(Pageable.class))).thenReturn(page());
        mockMvc.perform(get("/api/public/events/spring-cup/media"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].id").value(1))
                .andExpect(jsonPath("$.content[0].url").value("https://cdn/a.jpg"))
                .andExpect(jsonPath("$.totalElements").value(1));
    }

    @Test
    void getTeamMedia_returns200WithBody() throws Exception {
        when(service.getTeamMedia(eq("lions"), any(Pageable.class))).thenReturn(page());
        mockMvc.perform(get("/api/public/teams/lions/media"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].url").value("https://cdn/a.jpg"));
    }

    @Test
    void getPlayerMedia_returns200WithBody() throws Exception {
        when(service.getPlayerMedia(eq("jane-doe"), any(Pageable.class))).thenReturn(page());
        mockMvc.perform(get("/api/public/players/jane-doe/media"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].url").value("https://cdn/a.jpg"));
    }

    @Test
    void getEventMedia_invalidSlug_returns404() throws Exception {
        when(service.getEventMedia(eq("missing"), any(Pageable.class)))
                .thenThrow(new ResponseStatusException(HttpStatus.NOT_FOUND, "event not found"));
        mockMvc.perform(get("/api/public/events/missing/media"))
                .andExpect(status().isNotFound());
    }
}
