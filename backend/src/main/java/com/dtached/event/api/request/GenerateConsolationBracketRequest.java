package com.dtached.event.api.request;

import jakarta.validation.constraints.NotEmpty;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * Request payload for generating a CONSOLATION (placement-ladder) bracket.
 *
 * <p>{@code placementTeamIds} are the losers from the quarterfinal or
 * semifinal round of a completed main bracket, ordered by remaining seed
 * (position 0 = highest remaining seed). Size must be a power of two
 * (2, 4, or 8).
 *
 * <p>References issue #769 — Tournament v2 B.10.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class GenerateConsolationBracketRequest {

    @NotEmpty(message = "placementTeamIds must not be empty")
    private List<Long> placementTeamIds;
}
