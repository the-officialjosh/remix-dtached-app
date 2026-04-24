package com.dtached.event.application.service;

import com.dtached.event.domain.entity.BracketCorrection;
import com.dtached.event.domain.entity.BracketNode;
import com.dtached.event.infrastructure.repository.BracketCorrectionRepository;
import com.dtached.event.infrastructure.repository.BracketNodeRepository;
import com.dtached.team.domain.entity.Team;
import com.dtached.team.infrastructure.repository.TeamRepository;

import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Admin-driven winner override for a single {@link BracketNode}, with a
 * durable {@link BracketCorrection} audit row.
 *
 * <p>This is intentionally separate from {@link BracketAdvancementService}:
 * that service reacts to game-finalization events and may pick the wrong
 * team if the game was scored incorrectly. The admin correction path writes
 * a reviewable history entry and lets ops re-seed downstream nodes manually.
 *
 * <p>Issue #811 — Tournament v2 B.14.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AdminBracketCorrectionService {

    private final BracketNodeRepository       bracketNodeRepository;
    private final BracketCorrectionRepository correctionRepository;
    private final TeamRepository              teamRepository;

    /**
     * Overrides the winner of a bracket node and records the change.
     *
     * @param bracketNodeId id of the {@link BracketNode} being corrected
     * @param newWinnerId   id of the team that should be recorded as the winner
     * @param adminUserId   acting admin user id (nullable)
     * @param reason        free-text explanation (nullable, max 500 chars)
     * @return the persisted {@link BracketCorrection} audit row
     * @throws EntityNotFoundException if the node or team cannot be found
     * @throws IllegalArgumentException if the new winner is not one of the
     *                                  node's home/away teams
     */
    @Transactional
    public BracketCorrection correctWinner(Long bracketNodeId,
                                            Long newWinnerId,
                                            Long adminUserId,
                                            String reason) {
        BracketNode node = bracketNodeRepository.findById(bracketNodeId)
                .orElseThrow(() -> new EntityNotFoundException(
                        "BracketNode not found: id=" + bracketNodeId));

        Team newWinner = teamRepository.findById(newWinnerId)
                .orElseThrow(() -> new EntityNotFoundException(
                        "Team not found: id=" + newWinnerId));

        Long homeId = node.getHomeTeam() == null ? null : node.getHomeTeam().getId();
        Long awayId = node.getAwayTeam() == null ? null : node.getAwayTeam().getId();
        if (!newWinnerId.equals(homeId) && !newWinnerId.equals(awayId)) {
            throw new IllegalArgumentException(
                    "Team " + newWinnerId + " is not a participant in bracket node " + bracketNodeId);
        }

        Team oldWinner = node.getWinnerTeam();
        node.setWinnerTeam(newWinner);
        bracketNodeRepository.save(node);

        BracketCorrection correction = BracketCorrection.builder()
                .bracketNode(node)
                .oldWinnerTeam(oldWinner)
                .newWinnerTeam(newWinner)
                .adminUserId(adminUserId)
                .reason(reason)
                .build();
        BracketCorrection saved = correctionRepository.save(correction);

        log.info("AdminBracketCorrectionService: node {} winner {} -> {} (admin={}, reason={})",
                bracketNodeId,
                oldWinner == null ? null : oldWinner.getId(),
                newWinnerId,
                adminUserId,
                reason);
        return saved;
    }
}
