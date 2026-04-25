package com.dtached.player.api.controller;

import com.dtached.auth.application.service.UserService;
import com.dtached.auth.domain.entity.User;
import com.dtached.player.api.response.ProfileReviewResponse;
import com.dtached.player.application.service.ProfileReviewService;
import com.dtached.player.domain.entity.Player;
import com.dtached.player.domain.entity.ProfileReview;
import com.dtached.player.infrastructure.mapper.ProfileReviewMapper;
import com.dtached.player.infrastructure.repository.PlayerRepository;
import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.web.bind.annotation.*;

/**
 * Player-facing endpoint to read the latest review status on their own
 * scouting profile (issue #790, F.10).
 *
 * <p>Self-or-admin guard: the authenticated user must either own the player
 * record or have the ADMIN role. Anything else gets a 403.
 */
@RestController
@RequestMapping("/api/v1/players")
@PreAuthorize("isAuthenticated()")
@RequiredArgsConstructor
public class PlayerProfileReviewController {

    private final ProfileReviewService reviewService;
    private final ProfileReviewMapper reviewMapper;
    private final PlayerRepository playerRepository;
    private final UserService userService;

    @GetMapping("/{id}/review-status")
    public ResponseEntity<ProfileReviewResponse> getReviewStatus(
            @PathVariable Long id,
            Authentication auth) {
        Player player = playerRepository.findById(id)
                .orElseThrow(() -> new EntityNotFoundException("Player not found: " + id));

        boolean isAdmin = auth.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .anyMatch("ROLE_ADMIN"::equals);
        if (!isAdmin) {
            User caller = userService.findByEmail(auth.getName());
            boolean owns = player.getUser() != null
                    && player.getUser().getId().equals(caller.getId());
            if (!owns) {
                throw new AccessDeniedException("Cannot view review status for this player");
            }
        }

        ProfileReview review = reviewService.findLatest(id)
                .orElseThrow(() -> new EntityNotFoundException(
                        "No review record for player " + id));
        return ResponseEntity.ok(reviewMapper.toResponse(review));
    }
}
