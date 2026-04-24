package com.dtached.event.api.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.Builder;
import lombok.Value;

import java.time.LocalDateTime;

/**
 * Public-safe projection of a single {@code GameStatusHistory} row. Drives
 * the game-detail timeline on the public scoreboard (A.7 / #729). Never
 * exposes PII — {@code changedByName} is the user's display name or {@code
 * null} if the change was system-driven or the actor cannot be resolved.
 * Vetted against {@link com.dtached.shared.api.dto.publicapi.PublicDtoFilter}
 * {@code NEVER_PUBLIC_FIELDS}.
 */
@Value
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public class PublicGameStatusHistoryEntry {
    Long id;
    String from;
    String to;
    LocalDateTime changedAt;
    String changedByName;
    String reason;
}
