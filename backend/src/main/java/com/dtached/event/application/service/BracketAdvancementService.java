package com.dtached.event.application.service;

import com.dtached.event.application.event.GameFinalizedEvent;
import com.dtached.event.domain.entity.BracketNode;
import com.dtached.event.domain.entity.Game;
import com.dtached.event.infrastructure.repository.BracketNodeRepository;
import com.dtached.event.infrastructure.repository.GameRepository;
import com.dtached.team.domain.entity.Team;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Advances the winner of a finalized game into its downstream bracket node.
 *
 * <p>Subscribes to {@link GameFinalizedEvent} published by
 * {@link GameStatusTransitionService}. Intentionally decoupled from the state
 * machine: failures here are logged but never roll back the game-finalization
 * transaction. Consistent with CLAUDE.md's "audit-log best-effort" pattern.
 *
 * <p>Issue #791 — Tournament v2 B.13.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class BracketAdvancementService {

    private final BracketNodeRepository bracketNodeRepository;
    private final GameRepository        gameRepository;

    @EventListener
    public void onGameFinalized(GameFinalizedEvent event) {
        try {
            advanceWinner(event.gameId());
        } catch (Exception ex) {
            log.warn("BracketAdvancementService: failed to advance winner for game {} — ignored",
                    event.gameId(), ex);
        }
    }

    /**
     * Visible for direct invocation from tests and admin correction flows.
     * Idempotent: calling it again for the same node is a no-op when the
     * winner has already been placed.
     */
    @Transactional
    public Optional<BracketNode> advanceWinner(Long gameId) {
        if (gameId == null) return Optional.empty();

        List<BracketNode> nodes = bracketNodeRepository.findByGameId(gameId);
        if (nodes.isEmpty()) {
            log.debug("BracketAdvancementService: game {} is not attached to a bracket node", gameId);
            return Optional.empty();
        }

        Optional<Game> gameOpt = gameRepository.findById(gameId);
        if (gameOpt.isEmpty()) {
            log.warn("BracketAdvancementService: game {} not found", gameId);
            return Optional.empty();
        }
        Game game = gameOpt.get();

        Team winner = determineWinner(game);
        if (winner == null) {
            log.debug("BracketAdvancementService: game {} has no determinable winner (tie or missing data)", gameId);
            return Optional.empty();
        }

        BracketNode current = nodes.get(0);
        // Record the winner on the current node (idempotent).
        current.setWinnerTeam(winner);
        bracketNodeRepository.save(current);

        BracketNode downstream = current.getWinnerAdvancesToNode();
        if (downstream == null) {
            // This was the final round — no further advancement.
            return Optional.of(current);
        }

        placeTeamInSlot(downstream, winner, current);
        bracketNodeRepository.save(downstream);
        log.info("BracketAdvancementService: advanced team {} from node {} to node {}",
                winner.getId(), current.getNodeNumber(), downstream.getNodeNumber());
        return Optional.of(downstream);
    }

    /**
     * Places {@code winner} into the correct (home/away) slot of {@code downstream}.
     *
     * <p>Resolution order:
     * <ol>
     *   <li>If a slot already holds this team, no-op (idempotent).</li>
     *   <li>If home slot is empty, fill home. Else fill away.</li>
     * </ol>
     * This assumes the generator populates downstream nodes with empty slots
     * and seeds (see single-elim generator in B.8). Admin correction can
     * overwrite either slot explicitly via a separate endpoint.
     */
    private void placeTeamInSlot(BracketNode downstream, Team winner, BracketNode source) {
        Long winnerId = winner.getId();
        Long home = downstream.getHomeTeam() == null ? null : downstream.getHomeTeam().getId();
        Long away = downstream.getAwayTeam() == null ? null : downstream.getAwayTeam().getId();

        if (Objects.equals(home, winnerId) || Objects.equals(away, winnerId)) {
            return; // already placed
        }
        if (home == null) {
            downstream.setHomeTeam(winner);
        } else if (away == null) {
            downstream.setAwayTeam(winner);
        } else {
            log.warn("BracketAdvancementService: downstream node {} already has both slots filled — " +
                            "admin correction needed (source node {})",
                    downstream.getNodeNumber(), source.getNodeNumber());
        }
    }

    private Team determineWinner(Game game) {
        Team home = game.getHomeTeam();
        Team away = game.getAwayTeam();
        if (home == null || away == null) return null;

        if (Boolean.TRUE.equals(game.getIsForfeit()) && game.getForfeitTeamId() != null) {
            return game.getForfeitTeamId().equals(home.getId()) ? away : home;
        }

        int hs = game.getHomeScore() == null ? 0 : game.getHomeScore();
        int as = game.getAwayScore() == null ? 0 : game.getAwayScore();
        if (hs == as) return null;
        return hs > as ? home : away;
    }
}
