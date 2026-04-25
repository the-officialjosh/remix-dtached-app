package com.dtached.event.api.controller;

import com.dtached.config.GlobalExceptionHandler;
import com.dtached.event.api.response.BracketResponseDTO;
import com.dtached.event.domain.entity.Bracket;
import com.dtached.event.domain.enums.BracketType;
import com.dtached.event.infrastructure.mapper.BracketMapper;
import com.dtached.event.infrastructure.repository.BracketRepository;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * MockMvc test for {@link PublicBracketController}.
 *
 * <p>Issue #788 — Tournament v2 B.12.
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class PublicBracketControllerTest {

    private MockMvc mockMvc;

    @Mock private BracketRepository bracketRepository;
    @Mock private BracketMapper     bracketMapper;

    @InjectMocks
    private PublicBracketController controller;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void getBracket_returns200() throws Exception {
        Bracket b = new Bracket();
        when(bracketRepository.findById(5L)).thenReturn(Optional.of(b));
        when(bracketMapper.toDTO(b)).thenReturn(
                BracketResponseDTO.builder().id(5L).eventId(7L).bracketType(BracketType.SINGLE_ELIM).build());

        mockMvc.perform(get("/api/public/brackets/5"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(5))
                .andExpect(jsonPath("$.bracketType").value("SINGLE_ELIM"));
    }

    @Test
    void getBracket_missing_returns404() throws Exception {
        when(bracketRepository.findById(404L)).thenReturn(Optional.empty());
        mockMvc.perform(get("/api/public/brackets/404"))
                .andExpect(status().isNotFound());
    }

    @Test
    void listBracketsForEvent_noTypeFilter_returnsAll() throws Exception {
        Bracket b1 = new Bracket();
        Bracket b2 = new Bracket();
        when(bracketRepository.findByEventId(7L)).thenReturn(List.of(b1, b2));
        when(bracketMapper.toDTO(any())).thenReturn(BracketResponseDTO.builder().build());

        mockMvc.perform(get("/api/public/events/7/brackets"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2));
    }

    @Test
    void listBracketsForEvent_withTypeFilter_returnsSingle() throws Exception {
        Bracket b = new Bracket();
        when(bracketRepository.findByEventIdAndBracketType(7L, BracketType.DOUBLE_ELIM))
                .thenReturn(Optional.of(b));
        when(bracketMapper.toDTO(b)).thenReturn(
                BracketResponseDTO.builder().bracketType(BracketType.DOUBLE_ELIM).build());

        mockMvc.perform(get("/api/public/events/7/brackets").param("type", "DOUBLE_ELIM"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].bracketType").value("DOUBLE_ELIM"));
    }

    @Test
    void listBracketsForEvent_typeFilterMissingBracket_returnsEmpty() throws Exception {
        when(bracketRepository.findByEventIdAndBracketType(7L, BracketType.CONSOLATION))
                .thenReturn(Optional.empty());

        mockMvc.perform(get("/api/public/events/7/brackets").param("type", "CONSOLATION"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }
}
