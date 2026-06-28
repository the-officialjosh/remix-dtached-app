package com.dtached.team.application.service;

import com.dtached.player.domain.entity.Player;
import com.dtached.player.domain.entity.PlayerCard;
import com.dtached.player.domain.entity.PlayerDivisionAssignment;
import com.dtached.team.domain.entity.Team;
import com.dtached.team.domain.entity.TeamDivision;
import com.dtached.auth.domain.entity.User;
import com.dtached.player.infrastructure.repository.PlayerCardRepository;
import com.dtached.player.infrastructure.repository.PlayerDivisionAssignmentRepository;
import com.dtached.player.infrastructure.repository.PlayerRepository;
import com.dtached.team.infrastructure.repository.TeamDivisionRepository;
import com.dtached.player.domain.event.PlayerCardIssued;
import com.dtached.team.domain.event.PlayerJoinedTeam;
import com.dtached.team.domain.event.TeamMembershipRevoked;
import com.dtached.shared.domain.enums.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import com.dtached.auth.application.service.UserService;
import com.dtached.auth.domain.entity.User;
import com.dtached.team.application.service.TeamAuthorizationHelper;
import com.dtached.team.application.service.TeamService;
import com.dtached.team.domain.entity.Team;
import com.dtached.team.domain.entity.TeamDivision;
import com.dtached.team.infrastructure.repository.TeamDivisionRepository;
import com.dtached.audit.application.service.AuditService;
import com.dtached.player.domain.entity.Player;
import com.dtached.player.domain.entity.PlayerCard;
import com.dtached.player.domain.entity.PlayerDivisionAssignment;
import com.dtached.player.infrastructure.repository.PlayerCardRepository;
import com.dtached.player.infrastructure.repository.PlayerDivisionAssignmentRepository;
import com.dtached.player.infrastructure.repository.PlayerRepository;

/**
 * Manages player-side team membership and the player card lifecycle:
 * join/approve/reject/activate, and card issuance + payment flip.
 *
 * <p>Extracted from {@code MembershipService} (#529) to satisfy the
 * "≤5 repositories per service" exit criterion of #326.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class PlayerMembershipService {

    private final PlayerRepository playerRepository;
    private final PlayerCardRepository playerCardRepository;
    private final PlayerDivisionAssignmentRepository playerDivisionAssignmentRepository;
    private final TeamDivisionRepository teamDivisionRepository;
    private final UserService userService;
    private final TeamService teamService;
    private final TeamAuthorizationHelper authHelper;
    private final AuditService auditService;
    private final ApplicationEventPublisher events;

    // ─── Player Membership ──────────────────────────────────────

    /**
     * Get all teams a player belongs to.
     */
    public List<Map<String, Object>> getPlayerTeams(String email) {
        User user = userService.findByEmail(email);
        // One fetch-join query hydrates each player's team, then we keep only the
        // rows the player UI should see — drop team-less onboarding stubs and past
        // REJECTED joins so this mirrors the coach view. Keeps ACTIVE /
        // APPROVED_PENDING_PAYMENT / PENDING_APPROVAL so in-flight joins still render.
        List<Player> players = playerRepository.findByUserIdWithTeam(user.getId()).stream()
                .filter(p -> p.getTeam() != null)
                .filter(p -> !"REJECTED".equals(p.getMembershipStatus()))
                .collect(Collectors.toList());
        if (players.isEmpty()) return List.of();

        // Batch-load cards + active division assignments in two queries instead of
        // two per player (the old 3N+1). PlayerCard / PlayerDivisionAssignment.player
        // are LAZY, so getPlayer().getId() reads the FK off the proxy without a query.
        List<Long> playerIds = players.stream().map(Player::getId).collect(Collectors.toList());
        Map<Long, PlayerCard> cardByPlayerId = playerCardRepository.findByPlayerIdIn(playerIds).stream()
                .collect(Collectors.toMap(c -> c.getPlayer().getId(), c -> c, (a, b) -> a));
        Map<Long, Long> activeDivCountByPlayerId = playerDivisionAssignmentRepository
                .findByPlayerIdInAndStatus(playerIds, DivisionAssignmentStatus.ACTIVE).stream()
                .collect(Collectors.groupingBy(a -> a.getPlayer().getId(), Collectors.counting()));

        return players.stream().map(p -> {
            PlayerCard card = cardByPlayerId.get(p.getId());
            var map = new java.util.LinkedHashMap<String, Object>();
            map.put("playerId", p.getId());
            map.put("teamId", p.getTeam().getId());
            map.put("teamName", p.getTeam().getName());
            map.put("membershipStatus", p.getMembershipStatus());
            map.put("playerStatus", p.getStatus());
            map.put("hasCard", card != null);
            map.put("cardPaymentStatus", card != null ? card.getPaymentStatus() : "NONE");
            map.put("divisionCount", activeDivCountByPlayerId.getOrDefault(p.getId(), 0L).intValue());
            return (Map<String, Object>) map;
        }).collect(Collectors.toList());
    }

    /**
     * Create a pending player membership for a team.
     * If player already belongs to the team, only add division assignments.
     */
    @Transactional
    public Player joinTeamAsPlayer(Long userId, Long teamId, List<Long> divisionIds) {
        User user = userService.findById(userId);
        Team team = teamService.findById(teamId);

        // Check account type
        if (user.getAccountType() == AccountType.COACH) {
            throw new IllegalStateException("Coach accounts cannot join teams as players.");
        }

        // Reuse the user's canonical Player rather than creating a new row per
        // (user, team). Creating one here is what produced duplicate Player
        // records (one per join): a person's team/card/stats split across rows
        // while the rest of the app loads only findFirstByUserId. (#985)
        Player player = playerRepository.findFirstByUserId(userId).orElse(null);
        if (player != null) {
            Long currentTeamId = player.getTeam() != null ? player.getTeam().getId() : null;
            if (teamId.equals(currentTeamId)) {
                // Already on this team: idempotent, just (re)add divisions.
                addDivisionAssignments(player, divisionIds);
                log.info("[MEMBERSHIP] Player {} already on team {} - added divisions only",
                        user.getEmail(), team.getName());
                return player;
            }
            if (currentTeamId != null) {
                // One Player per user: a person can't hold two teams at once.
                throw new IllegalStateException("You are already a member of "
                        + player.getTeam().getName() + ". Leave that team before joining another.");
            }
            // Free-agent canonical record: assign this team to it.
            player.setTeam(team);
            player.setMembershipStatus("PENDING_APPROVAL");
            playerRepository.save(player);
        } else {
            // No Player yet for this user: create one for the membership.
            player = playerRepository.save(Player.builder()
                    .user(user)
                    .team(team)
                    .firstName(user.getFirstName())
                    .lastName(user.getLastName())
                    .status("FREE_AGENT")
                    .membershipStatus("PENDING_APPROVAL")
                    .build());
        }

        issuePlayerCardIfMissing(player);
        addDivisionAssignments(player, divisionIds);

        log.info("[MEMBERSHIP] Player {} requested to join team {}", user.getEmail(), team.getName());

        // RFC B1: audit + head-coach notification are handled by listeners.
        String displayName = buildDisplayName(user);
        events.publishEvent(PlayerJoinedTeam.of(
                player.getId(), user.getId(), team.getId(),
                team.getName(), user.getEmail(), displayName,
                divisionIds == null ? List.of() : divisionIds));

        return player;
    }

    /**
     * Ensure the player has a card, creating one (and publishing
     * {@link PlayerCardIssued}) only when absent, so reusing an existing Player
     * on join never issues a duplicate card.
     */
    private void issuePlayerCardIfMissing(Player player) {
        if (playerCardRepository.findByPlayerId(player.getId()).isPresent()) {
            return;
        }
        PlayerCard card = playerCardRepository.save(PlayerCard.builder()
                .player(player)
                .cardNumber("PC-" + String.format("%06d", player.getId()))
                .status("PENDING")
                .paymentStatus("PENDING")
                .build());
        events.publishEvent(PlayerCardIssued.of(
                card.getId(), player.getId(),
                player.getUser() != null ? player.getUser().getId() : null,
                card.getCardNumber(), card.getStatus()));
    }

    /**
     * Head coach approves a pending player membership.
     */
    @Transactional
    public void approvePlayerMembership(Long playerId, Long approverUserId) {
        User approver = userService.findById(approverUserId);
        Player player = playerRepository.findById(playerId)
                .orElseThrow(() -> new RuntimeException("Player not found"));
        if (!"PENDING_APPROVAL".equals(player.getMembershipStatus())) {
            throw new IllegalStateException("Player is not pending approval");
        }
        requireMembershipManager(approver, player.getTeam().getId());

        player.setMembershipStatus("APPROVED_PENDING_PAYMENT");
        player.setStatus("ON_TEAM");
        playerRepository.save(player);

        // Activate division assignments
        var divAssignments = playerDivisionAssignmentRepository.findByPlayerId(playerId);
        divAssignments.forEach(da -> {
            if (da.getStatus() == DivisionAssignmentStatus.PENDING) {
                da.activate(approver);
            }
        });
        playerDivisionAssignmentRepository.saveAll(divAssignments);

        // Update card status and publish RFC B1 event so listeners can fire
        // the "Your player card is active" notification (issue #350).
        playerCardRepository.findByPlayerId(playerId).ifPresent(card -> {
            card.activate();
            playerCardRepository.save(card);
            Long cardUserId = player.getUser() != null ? player.getUser().getId() : null;
            events.publishEvent(PlayerCardIssued.of(
                    card.getId(), player.getId(), cardUserId,
                    card.getCardNumber(), card.getStatus()));
        });

        auditService.logAction("PLAYERS", playerId, "MEMBERSHIP_APPROVED", null, null,
                "Membership approved by user " + approverUserId);
        log.info("[MEMBERSHIP] Player {} approved", playerId);
    }

    /**
     * Reject a pending player membership.
     */
    @Transactional
    public void rejectPlayerMembership(Long playerId, Long rejecterUserId) {
        User rejecter = userService.findById(rejecterUserId);
        Player player = playerRepository.findById(playerId)
                .orElseThrow(() -> new RuntimeException("Player not found"));
        requireMembershipManager(rejecter, player.getTeam().getId());

        player.setMembershipStatus("REJECTED");
        playerRepository.save(player);

        var divAssignments = playerDivisionAssignmentRepository.findByPlayerId(playerId);
        divAssignments.forEach(da -> da.setStatus(DivisionAssignmentStatus.REJECTED));
        playerDivisionAssignmentRepository.saveAll(divAssignments);

        // RFC B1: audit + user-facing notification handled by listeners.
        String userEmail = player.getUser() != null ? player.getUser().getEmail() : null;
        Long userId = player.getUser() != null ? player.getUser().getId() : null;
        events.publishEvent(TeamMembershipRevoked.of(
                "PLAYER",
                playerId,
                userId,
                userEmail,
                player.getTeam().getId(),
                player.getTeam().getName(),
                "REJECTED",
                rejecterUserId));
    }

    /**
     * Activate membership after payment is completed.
     */
    @Transactional
    public void activateAfterPayment(Long playerId) {
        Player player = playerRepository.findById(playerId)
                .orElseThrow(() -> new RuntimeException("Player not found"));
        if (!"APPROVED_PENDING_PAYMENT".equals(player.getMembershipStatus())) {
            throw new IllegalStateException("Player is not in APPROVED_PENDING_PAYMENT state");
        }
        player.setMembershipStatus("ACTIVE");
        playerRepository.save(player);

        // Flip the card's payment status to PAID and publish the RFC B1 event
        // so listeners can fire the "Player card purchase confirmed"
        // notification (issue #350).
        playerCardRepository.findByPlayerId(playerId).ifPresent(card -> {
            card.confirmPayment();
            playerCardRepository.save(card);
            Long cardUserId = player.getUser() != null ? player.getUser().getId() : null;
            events.publishEvent(PlayerCardIssued.of(
                    card.getId(), player.getId(), cardUserId,
                    card.getCardNumber(), "PAID"));
        });

        log.info("[MEMBERSHIP] Player {} activated after payment", playerId);
    }

    /**
     * Returns the player card data for a user on a given team, formatted for
     * the player-card endpoint.
     */
    public Map<String, Object> getPlayerCardData(String email, Long teamId) {
        User user = userService.findByEmail(email);
        Player player = playerRepository.findByUserIdAndTeamId(user.getId(), teamId)
                .orElseThrow(() -> new RuntimeException("Not a member of this team"));
        PlayerCard card = playerCardRepository.findByPlayerId(player.getId())
                .orElseThrow(() -> new RuntimeException("No player card found"));
        Map<String, Object> result = new java.util.LinkedHashMap<>();
        result.put("cardId", card.getId());
        result.put("cardNumber", card.getCardNumber() != null ? card.getCardNumber() : "");
        result.put("status", card.getStatus());
        result.put("paymentStatus", card.getPaymentStatus());
        result.put("teamId", teamId);
        result.put("teamName", player.getTeam().getName());
        result.put("playerName", player.getFullName());
        return result;
    }

    // ─── Helpers ────────────────────────────────────────────────

    private void addDivisionAssignments(Player player, List<Long> divisionIds) {
        if (divisionIds == null || divisionIds.isEmpty()) return;
        for (Long divId : divisionIds) {
            if (playerDivisionAssignmentRepository.existsByPlayerIdAndDivisionId(player.getId(), divId)) {
                continue; // Already assigned
            }
            TeamDivision div = teamDivisionRepository.findById(divId)
                    .orElseThrow(() -> new RuntimeException("Division not found: " + divId));
            playerDivisionAssignmentRepository.save(PlayerDivisionAssignment.builder()
                    .player(player)
                    .division(div)
                    .status(DivisionAssignmentStatus.PENDING)
                    .build());
        }
    }

    private void requireMembershipManager(User actor, Long teamId) {
        authHelper.requireManagerRole(actor, teamId,
                Set.of(TeamStaffRole.HEAD_COACH, TeamStaffRole.TEAM_MANAGER),
                "Only head coaches or team managers can approve team memberships");
    }

    /**
     * Returns a human-readable display name for the user. Prefers first + last name;
     * falls back to the email local-part so that raw email addresses never appear
     * in notification bodies (PII reduction for SMS/push channels).
     */
    private String buildDisplayName(User user) {
        String first = user.getFirstName();
        String last = user.getLastName();
        if (first != null && !first.isBlank()) {
            return last != null && !last.isBlank() ? first + " " + last : first;
        }
        // Fallback: use the local-part of the email (before @).
        // Guard against null email — DB enforces non-null but Java side has no
        // Bean Validation, and test fixtures / future factory methods may omit it.
        String email = user.getEmail();
        if (email == null) {
            return "user " + user.getId();
        }
        int atIdx = email.indexOf('@');
        return atIdx > 0 ? email.substring(0, atIdx) : email;
    }
}
