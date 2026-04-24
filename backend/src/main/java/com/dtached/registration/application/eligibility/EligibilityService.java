package com.dtached.registration.application.eligibility;

import com.dtached.event.domain.entity.TournamentEvent;
import com.dtached.event.infrastructure.repository.EventRepository;
import com.dtached.player.domain.entity.Player;
import com.dtached.player.infrastructure.repository.PlayerRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

/**
 * Rules engine that decides whether a player is eligible to register for a
 * tournament event (#881 H.10).
 *
 * <p>Rules are independent {@link EligibilityRule} beans; Spring injects them
 * in discovery order. The service loads the player + event once, builds an
 * {@link EligibilityContext}, then collects every rule's verdict — it does
 * <em>not</em> short-circuit on the first failure so the caller can surface
 * every blocker at once. Missing player / missing event short-circuit with a
 * single denial reason because subsequent rules can't do useful work without
 * the base entities.</p>
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class EligibilityService {

    private final PlayerRepository playerRepository;
    private final EventRepository eventRepository;
    private final List<EligibilityRule> rules;

    @Transactional(readOnly = true)
    public EligibilityResult check(Long playerId, Long eventId) {
        Player player = playerId == null ? null : playerRepository.findById(playerId).orElse(null);
        TournamentEvent event = eventId == null ? null : eventRepository.findById(eventId).orElse(null);

        List<EligibilityReason> reasons = new ArrayList<>();
        if (player == null) reasons.add(EligibilityReason.PLAYER_NOT_FOUND);
        if (event == null) reasons.add(EligibilityReason.EVENT_NOT_FOUND);
        if (!reasons.isEmpty()) {
            return EligibilityResult.denied(reasons);
        }

        EligibilityContext ctx = new EligibilityContext(player, event);
        for (EligibilityRule rule : rules) {
            rule.evaluate(ctx).ifPresent(reasons::add);
        }
        return reasons.isEmpty() ? EligibilityResult.ok() : EligibilityResult.denied(reasons);
    }
}
