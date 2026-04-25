package com.dtached.admin.api.controller;

import com.dtached.player.api.request.ProfileReviewReasonRequest;
import com.dtached.player.api.response.ProfileReviewResponse;
import com.dtached.player.application.service.ProfileReviewService;
import com.dtached.player.domain.entity.Player;
import com.dtached.player.domain.entity.ProfileReview;
import com.dtached.player.domain.enums.ProfileReviewStatus;
import com.dtached.player.infrastructure.mapper.ProfileReviewMapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.junit.jupiter.api.AfterEach;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@ExtendWith(MockitoExtension.class)
class AdminProfileReviewControllerTest {

    private MockMvc mockMvc;
    private final ObjectMapper objectMapper = new ObjectMapper();

    @Mock private ProfileReviewService reviewService;
    @Mock private ProfileReviewMapper reviewMapper;
    @InjectMocks private AdminProfileReviewController controller;

    private static final UsernamePasswordAuthenticationToken ADMIN_AUTH =
            new UsernamePasswordAuthenticationToken("admin@test.com", null, java.util.List.of());

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(new com.dtached.config.GlobalExceptionHandler())
                .build();
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    private ProfileReview review(Long id) {
        return ProfileReview.builder()
                .id(id)
                .player(Player.builder().id(99L).firstName("Jane").lastName("Doe").build())
                .status(ProfileReviewStatus.PENDING)
                .build();
    }

    private ProfileReviewResponse response(Long id) {
        return ProfileReviewResponse.builder()
                .id(id).playerId(99L).playerName("Jane Doe")
                .status(ProfileReviewStatus.PENDING).build();
    }

    @Test
    void list_returnsPaginatedShape() throws Exception {
        Page<ProfileReview> page = new PageImpl<>(List.of(review(1L)));
        when(reviewService.listByStatus(eq(ProfileReviewStatus.PENDING), any())).thenReturn(page);
        when(reviewMapper.toResponse(any())).thenReturn(response(1L));

        mockMvc.perform(get("/api/v1/admin/profile-reviews")
                        )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].id").value(1))
                .andExpect(jsonPath("$.totalElements").value(1));
    }

    @Test
    void approve_returnsApprovedResponse() throws Exception {
        when(reviewService.approve(eq(99L), anyString()))
                .thenReturn(review(2L));
        when(reviewMapper.toResponse(any())).thenReturn(
                ProfileReviewResponse.builder().id(2L).playerId(99L)
                        .status(ProfileReviewStatus.APPROVED).build());

        mockMvc.perform(post("/api/v1/admin/profile-reviews/99/approve").principal(ADMIN_AUTH)
                        )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("APPROVED"));

        verify(reviewService).approve(eq(99L), anyString());
    }

    @Test
    void reject_requiresReason() throws Exception {
        ProfileReviewReasonRequest body = new ProfileReviewReasonRequest("");
        mockMvc.perform(post("/api/v1/admin/profile-reviews/99/reject").principal(ADMIN_AUTH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body))
                        )
                .andExpect(status().isBadRequest());
    }

    @Test
    void reject_callsServiceWithReason() throws Exception {
        when(reviewService.reject(eq(99L), anyString(), eq("links")))
                .thenReturn(review(3L));
        when(reviewMapper.toResponse(any())).thenReturn(
                ProfileReviewResponse.builder().id(3L).playerId(99L)
                        .status(ProfileReviewStatus.REJECTED).reason("links").build());

        ProfileReviewReasonRequest body = new ProfileReviewReasonRequest("links");
        mockMvc.perform(post("/api/v1/admin/profile-reviews/99/reject").principal(ADMIN_AUTH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body))
                        )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("REJECTED"));
    }

    @Test
    void requestChanges_callsServiceWithReason() throws Exception {
        when(reviewService.requestChanges(eq(99L), anyString(), eq("clarify dates")))
                .thenReturn(review(4L));
        when(reviewMapper.toResponse(any())).thenReturn(
                ProfileReviewResponse.builder().id(4L).playerId(99L)
                        .status(ProfileReviewStatus.CHANGES_REQUESTED).reason("clarify dates").build());

        ProfileReviewReasonRequest body = new ProfileReviewReasonRequest("clarify dates");
        mockMvc.perform(post("/api/v1/admin/profile-reviews/99/request-changes").principal(ADMIN_AUTH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body))
                        )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CHANGES_REQUESTED"));
    }
}
