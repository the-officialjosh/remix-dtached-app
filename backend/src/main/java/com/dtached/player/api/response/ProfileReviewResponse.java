package com.dtached.player.api.response;

import com.dtached.player.domain.enums.ProfileReviewStatus;
import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * Detail response for a single {@code profile_review} row (issue #790).
 *
 * <p>Used by both the admin detail endpoint and the player self-status
 * endpoint — the latter is exposed to the player so they can see why their
 * profile was rejected or what changes were requested.
 */
@Data
@Builder
public class ProfileReviewResponse {
    private Long id;
    private Long playerId;
    private String playerName;
    private String position;
    private String schoolClub;
    private String photoUrl;
    private String teamName;
    private ProfileReviewStatus status;
    private LocalDateTime submittedAt;
    private LocalDateTime reviewedAt;
    private String reviewedByEmail;
    private String reason;
}
