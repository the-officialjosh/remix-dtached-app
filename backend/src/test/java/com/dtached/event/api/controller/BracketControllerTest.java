package com.dtached.event.api.controller;

import com.dtached.config.GlobalExceptionHandler;
import com.dtached.event.api.request.GenerateConsolationBracketRequest;
import com.dtached.event.api.request.GenerateDoubleElimBracketRequest;
import com.dtached.event.api.response.BracketResponseDTO;
import com.dtached.event.application.service.ConsolationBracketGeneratorService;
import com.dtached.event.application.service.DoubleEliminationBracketGeneratorService;
import com.dtached.event.domain.entity.Bracket;
import com.dtached.event.domain.enums.BracketType;
import com.dtached.event.infrastructure.mapper.BracketMapper;
import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.authorization.AuthorizationDeniedException;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.junit.jupiter.SpringExtension;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Covers {@link BracketController}.
 *
 * <p>Happy-path and validation cases use standalone MockMvc. The admin-only
 * {@code @PreAuthorize("hasRole('ADMIN')")} guard is verified by calling the
 * Spring-proxied controller directly — standalone MockMvc bypasses
 * method-security AOP, which would mask a missing annotation.
 *
 * <p>References issue #765 — Tournament v2 B.9.
 */
@ExtendWith(SpringExtension.class)
@ContextConfiguration(classes = BracketControllerTest.TestConfig.class)
class BracketControllerTest {

    @Configuration
    @EnableMethodSecurity
    static class TestConfig {
        @Bean
        DoubleEliminationBracketGeneratorService generatorService() {
            return mock(DoubleEliminationBracketGeneratorService.class);
        }

        @Bean
        ConsolationBracketGeneratorService consolationGeneratorService() {
            return mock(ConsolationBracketGeneratorService.class);
        }

        @Bean
        BracketMapper bracketMapper() {
            return mock(BracketMapper.class);
        }

        @Bean
        BracketController bracketController(
                DoubleEliminationBracketGeneratorService g,
                ConsolationBracketGeneratorService c,
                BracketMapper m) {
            return new BracketController(g, c, m);
        }
    }

    // Proxied-by-Spring instance for method-security checks.
    @Autowired private BracketController proxiedController;
    @Autowired private DoubleEliminationBracketGeneratorService service;
    @Autowired private ConsolationBracketGeneratorService consolationService;
    @Autowired private BracketMapper mapper;

    // Non-proxied instance for MockMvc happy-path / validation tests — standalone
    // MockMvc should bypass method security entirely so we can exercise request
    // parsing and exception handling without an authenticated principal.
    private BracketController rawController;
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        rawController = new BracketController(service, consolationService, mapper);
        mvc = MockMvcBuilders.standaloneSetup(rawController)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
        SecurityContextHolder.clearContext();
        Mockito.reset(service, consolationService, mapper);
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    // ────────────────────────────── 200 ──────────────────────────────

    @Test
    void generateDoubleElim_returns201WithBracketDTO() throws Exception {
        Bracket bracket = Bracket.builder().bracketType(BracketType.DOUBLE_ELIM).build();
        bracket.setId(77L);
        BracketResponseDTO dto = BracketResponseDTO.builder()
                .id(77L).eventId(1L).bracketType(BracketType.DOUBLE_ELIM).nodes(List.of()).build();
        when(service.generate(eq(1L), anyList())).thenReturn(bracket);
        when(mapper.toDTO(bracket)).thenReturn(dto);

        mvc.perform(post("/api/v1/events/1/brackets/double-elim")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"seededTeamIds\":[10,20,30,40]}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(77))
                .andExpect(jsonPath("$.bracketType").value("DOUBLE_ELIM"));

        verify(service).generate(eq(1L), anyList());
    }

    // ────────────────────────────── 400 ──────────────────────────────

    @Test
    void generateDoubleElim_returns400WhenServiceRejectsInput() throws Exception {
        when(service.generate(eq(1L), anyList()))
                .thenThrow(new IllegalArgumentException("team count must be one of [4, 8, 16]"));

        mvc.perform(post("/api/v1/events/1/brackets/double-elim")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"seededTeamIds\":[1,2,3,4,5,6]}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void generateDoubleElim_returns400OnEmptyBody() throws Exception {
        mvc.perform(post("/api/v1/events/1/brackets/double-elim")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"seededTeamIds\":[]}"))
                .andExpect(status().isBadRequest());

        verify(service, never()).generate(any(), any());
    }

    // ────────────────────────────── 403 ──────────────────────────────

    @Test
    void generateDoubleElim_deniedForNonAdmin() {
        authenticateAs("user@dtached.com", "ROLE_USER");

        GenerateDoubleElimBracketRequest req =
                new GenerateDoubleElimBracketRequest(List.of(1L, 2L, 3L, 4L));

        // Spring Security 6 wraps the denial as AuthorizationDeniedException
        // (subclass of AccessDeniedException) when method-security blocks the call.
        Assertions.assertThatThrownBy(() -> proxiedController.generateDoubleElim(1L, req))
                .isInstanceOfAny(AccessDeniedException.class,
                                 AuthorizationDeniedException.class);

        verify(service, never()).generate(any(), any());
    }

    @Test
    void generateDoubleElim_allowedForAdmin() {
        Bracket bracket = Bracket.builder().bracketType(BracketType.DOUBLE_ELIM).build();
        bracket.setId(1L);
        when(service.generate(eq(1L), anyList())).thenReturn(bracket);
        when(mapper.toDTO(bracket)).thenReturn(BracketResponseDTO.builder().id(1L).build());

        authenticateAs("admin@dtached.com", "ROLE_ADMIN");

        proxiedController.generateDoubleElim(1L,
                new GenerateDoubleElimBracketRequest(List.of(1L, 2L, 3L, 4L)));

        verify(service).generate(eq(1L), anyList());
    }

    // ═══════════════════════════ CONSOLATION ═══════════════════════════

    @Test
    void generateConsolation_returns201WithBracketDTO() throws Exception {
        Bracket bracket = Bracket.builder().bracketType(BracketType.CONSOLATION).build();
        bracket.setId(55L);
        BracketResponseDTO dto = BracketResponseDTO.builder()
                .id(55L).eventId(1L).bracketType(BracketType.CONSOLATION).nodes(List.of()).build();
        when(consolationService.generate(eq(1L), anyList())).thenReturn(bracket);
        when(mapper.toDTO(bracket)).thenReturn(dto);

        mvc.perform(post("/api/v1/events/1/brackets/consolation")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"placementTeamIds\":[10,20,30,40]}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(55))
                .andExpect(jsonPath("$.bracketType").value("CONSOLATION"));

        verify(consolationService).generate(eq(1L), anyList());
    }

    @Test
    void generateConsolation_returns400WhenServiceRejectsInput() throws Exception {
        when(consolationService.generate(eq(1L), anyList()))
                .thenThrow(new IllegalArgumentException(
                        "placement team count must be one of [2, 4, 8]"));

        mvc.perform(post("/api/v1/events/1/brackets/consolation")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"placementTeamIds\":[1,2,3,4,5,6]}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void generateConsolation_returns400OnEmptyBody() throws Exception {
        mvc.perform(post("/api/v1/events/1/brackets/consolation")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"placementTeamIds\":[]}"))
                .andExpect(status().isBadRequest());

        verify(consolationService, never()).generate(any(), any());
    }

    @Test
    void generateConsolation_deniedForNonAdmin() {
        authenticateAs("user@dtached.com", "ROLE_USER");

        GenerateConsolationBracketRequest req =
                new GenerateConsolationBracketRequest(List.of(1L, 2L, 3L, 4L));

        Assertions.assertThatThrownBy(() -> proxiedController.generateConsolation(1L, req))
                .isInstanceOfAny(AccessDeniedException.class,
                                 AuthorizationDeniedException.class);

        verify(consolationService, never()).generate(any(), any());
    }

    @Test
    void generateConsolation_allowedForAdmin() {
        Bracket bracket = Bracket.builder().bracketType(BracketType.CONSOLATION).build();
        bracket.setId(2L);
        when(consolationService.generate(eq(1L), anyList())).thenReturn(bracket);
        when(mapper.toDTO(bracket)).thenReturn(BracketResponseDTO.builder().id(2L).build());

        authenticateAs("admin@dtached.com", "ROLE_ADMIN");

        proxiedController.generateConsolation(1L,
                new GenerateConsolationBracketRequest(List.of(1L, 2L, 3L, 4L)));

        verify(consolationService).generate(eq(1L), anyList());
    }

    // ──────────────────────────── helpers ────────────────────────────

    private void authenticateAs(String email, String role) {
        Authentication auth = new UsernamePasswordAuthenticationToken(
                email, null, List.of(new SimpleGrantedAuthority(role)));
        SecurityContextHolder.getContext().setAuthentication(auth);
    }
}
