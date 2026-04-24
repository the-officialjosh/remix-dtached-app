package com.dtached.event.api.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.Builder;
import lombok.Value;

import java.time.LocalDateTime;

/**
 * Returned by {@code POST /api/events/.../score-correction} (plan C.11).
 * Same shape is returned on a first-time apply and on an idempotent replay
 * so the client never branches on which case it got.
 */
@Value
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public class ScoreCorrectionResponse {
    Long correctionId;
    Long gameId;
    Long playId;
    Integer previousHomeScore;
    Integer previousAwayScore;
    Integer newHomeScore;
    Integer newAwayScore;
    String reason;
    Long correctedByUserId;
    LocalDateTime correctedAt;
    boolean idempotentReplay;
}
