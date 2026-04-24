package com.dtached.registration.application.eligibility;

import com.dtached.event.domain.entity.TournamentEvent;
import com.dtached.player.domain.entity.Player;

/**
 * Shared snapshot passed to each {@link EligibilityRule}. Loading the player
 * and event once in {@code EligibilityService} and threading them through the
 * rules avoids N repository round-trips per evaluation.
 */
public record EligibilityContext(Player player, TournamentEvent event) {}
