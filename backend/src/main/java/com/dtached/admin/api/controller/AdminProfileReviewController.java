package com.dtached.admin.api.controller;

import com.dtached.player.api.request.ProfileReviewReasonRequest;
import com.dtached.player.api.response.ProfileReviewResponse;
import com.dtached.player.application.service.ProfileReviewService;
import com.dtached.player.domain.enums.ProfileReviewStatus;
import com.dtached.player.infrastructure.mapper.ProfileReviewMapper;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * Admin moderation endpoints for the scouting profile review queue
 * (issue #790, F.10).
 *
 * <p>Class-level {@code @PreAuthorize} mirrors {@link AdminPlayerController}
 * — the queue and every action require ADMIN role.
 */
@RestController
@RequestMapping("/api/v1/admin/profile-reviews")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
public class AdminProfileReviewController {

    private final ProfileReviewService reviewService;
    private final ProfileReviewMapper reviewMapper;

    /**
     * Paginated review queue. Defaults to PENDING so admins land on
     * actionable rows; pass {@code status=ALL} (or omit) to see everything.
     */
    @GetMapping
    public ResponseEntity<Map<String, Object>> list(
            @RequestParam(required = false, defaultValue = "PENDING") String status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        ProfileReviewStatus parsed = parseStatusOrNull(status);
        Page<ProfileReviewResponse> result = reviewService
                .listByStatus(parsed, PageRequest.of(page, size,
                        Sort.by(Sort.Direction.DESC, "submittedAt")))
                .map(reviewMapper::toResponse);
        return ResponseEntity.ok(Map.of(
                "content", result.getContent(),
                "page", result.getNumber(),
                "size", result.getSize(),
                "totalElements", result.getTotalElements(),
                "totalPages", result.getTotalPages()
        ));
    }

    @GetMapping("/{playerId}")
    public ResponseEntity<ProfileReviewResponse> get(@PathVariable Long playerId) {
        return ResponseEntity.ok(reviewMapper.toResponse(reviewService.getReviewStatus(playerId)));
    }

    @PostMapping("/{playerId}/approve")
    public ResponseEntity<ProfileReviewResponse> approve(
            @PathVariable Long playerId,
            Authentication auth) {
        return ResponseEntity.ok(reviewMapper.toResponse(
                reviewService.approve(playerId, auth.getName())));
    }

    @PostMapping("/{playerId}/reject")
    public ResponseEntity<ProfileReviewResponse> reject(
            @PathVariable Long playerId,
            @Valid @RequestBody ProfileReviewReasonRequest body,
            Authentication auth) {
        return ResponseEntity.ok(reviewMapper.toResponse(
                reviewService.reject(playerId, auth.getName(), body.getReason())));
    }

    @PostMapping("/{playerId}/request-changes")
    public ResponseEntity<ProfileReviewResponse> requestChanges(
            @PathVariable Long playerId,
            @Valid @RequestBody ProfileReviewReasonRequest body,
            Authentication auth) {
        return ResponseEntity.ok(reviewMapper.toResponse(
                reviewService.requestChanges(playerId, auth.getName(), body.getReason())));
    }

    private ProfileReviewStatus parseStatusOrNull(String raw) {
        if (raw == null || raw.isBlank() || "ALL".equalsIgnoreCase(raw)) return null;
        try {
            return ProfileReviewStatus.valueOf(raw.toUpperCase());
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("Invalid status: " + raw);
        }
    }
}
