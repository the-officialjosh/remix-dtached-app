package com.dtached.service;

import com.dtached.events.CoachInvited;
import com.dtached.events.PlayerCardIssued;
import com.dtached.events.PlayerJoinedTeam;
import com.dtached.events.TeamMembershipRevoked;
import com.dtached.exception.UserNotFoundException;
import com.dtached.model.*;
import com.dtached.model.enums.*;
import com.dtached.repository.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Manages player and coach team memberships, division assignments,
 * player cards, and the approval workflow.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class MembershipService {

    private final UserRepository userRepository;
    private final UserService userService;
    private final PlayerRepository playerRepository;
    private final PlayerCardRepository playerCardRepository;
    private final PlayerDivisionAssignmentRepository playerDivisionAssignmentRepository;
    private final TeamStaffRepository teamStaffRepository;
    private final CoachDivisionScopeRepository coachDivisionScopeRepository;
    private final TeamDivisionRepository teamDivisionRepository;
    private final TeamRepository teamRepository;
    private final AuditService auditService;
    private final ApplicationEventPublisher events;

    // ─── Account Type Guard ─────────────────────────────────────

    /**
     * Set account type on a user. Can only be set once — irreversible.
     */
    @Transactional
    public void setAccountType(Long userId, AccountType accountType) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new RuntimeException("User not found"));
        if (user.getAccountType() != null) {
            throw new IllegalStateException("Account type is already set to " + user.getAccountType() + " and cannot be changed.");
        }
        user.setAccountType(accountType);
        userRepository.save(user);
        log.info("[ACCOUNT_TYPE] User {} set to {}", user.getEmail(), accountType);
    }

    // ─── Player Membership ──────────────────────────────────────

    /**
     * Get all teams a player belongs to.
     */
    public List<Map<String, Object>> getPlayerTeams(String email) {
        User user = userService.findByEmail(email);
        List<Player> players = playerRepository.findByUserId(user.getId());
        return players.stream().map(p -> {
            var card = playerCardRepository.findByPlayerId(p.getId()).orElse(null);
            var divs = playerDivisionAssignmentRepository.findByPlayerIdAndStatus(
                    p.getId(), DivisionAssignmentStatus.ACTIVE);
            var map = new java.util.LinkedHashMap<String, Object>();
            map.put("playerId", p.getId());
            map.put("teamId", p.getTeam() != null ? p.getTeam().getId() : null);
            map.put("teamName", p.getTeam() != null ? p.getTeam().getName() : null);
            map.put("membershipStatus", p.getMembershipStatus());
            map.put("playerStatus", p.getStatus());
            map.put("hasCard", card != null);
            map.put("cardPaymentStatus", card != null ? card.getPaymentStatus() : "NONE");
            map.put("divisionCount", divs.size());
            return (Map<String, Object>) map;
        }).collect(Collectors.toList());
    }

    /**
     * Create a pending player membership for a team.
     * If player already belongs to the team, only add division assignments.
     */
    @Transactional
    public Player joinTeamAsPlayer(Long userId, Long teamId, List<Long> divisionIds) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new RuntimeException("User not found"));
        Team team = teamRepository.findById(teamId)
                .orElseThrow(() -> new RuntimeException("Team not found"));

        // Check account type
        if (user.getAccountType() == AccountType.COACH) {
            throw new IllegalStateException("Coach accounts cannot join teams as players.");
        }

        // Check if already on this team
        var existing = playerRepository.findByUserIdAndTeamId(userId, teamId);
        if (existing.isPresent()) {
            // Reuse membership — just add divisions
            Player player = existing.get();
            addDivisionAssignments(player, divisionIds);
            log.info("[MEMBERSHIP] Player {} already on team {} — added divisions only", user.getEmail(), team.getName());
            return player;
        }

        // New team membership
        Player player = playerRepository.save(Player.builder()
                .user(user)
                .team(team)
                .firstName(user.getFirstName())
                .lastName(user.getLastName())
                .status("FREE_AGENT")
                .membershipStatus("PENDING_APPROVAL")
                .build());

        // Create player card
        PlayerCard card = playerCardRepository.save(PlayerCard.builder()
                .player(player)
                .cardNumber("PC-" + String.format("%06d", player.getId()))
                .status("PENDING")
                .paymentStatus("PENDING")
                .build());

        addDivisionAssignments(player, divisionIds);

        log.info("[MEMBERSHIP] Player {} requested to join team {}", user.getEmail(), team.getName());

        // RFC B1: audit + head-coach notification are handled by listeners.
        // One physical join request emits two events because the player and
        // the card are independent aggregates consumed by different listeners.
        String displayName = buildDisplayName(user);
        events.publishEvent(PlayerJoinedTeam.of(
                player.getId(), user.getId(), team.getId(),
                team.getName(), user.getEmail(), displayName,
                divisionIds == null ? List.of() : divisionIds));
        events.publishEvent(PlayerCardIssued.of(
                card.getId(), player.getId(), user.getId(),
                card.getCardNumber(), card.getStatus()));

        return player;
    }

    /**
     * Head coach approves a pending player membership.
     */
    @Transactional
    public void approvePlayerMembership(Long playerId, Long approverUserId) {
        User approver = requireUser(approverUserId);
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
                da.setStatus(DivisionAssignmentStatus.ACTIVE);
                da.setApprovedBy(userRepository.findById(approverUserId).orElse(null));
            }
        });
        playerDivisionAssignmentRepository.saveAll(divAssignments);

        // Update card status and publish RFC B1 event so listeners can fire
        // the "Your player card is active" notification (issue #350).
        playerCardRepository.findByPlayerId(playerId).ifPresent(card -> {
            card.setStatus("ACTIVE");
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
        User rejecter = requireUser(rejecterUserId);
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
            card.setPaymentStatus("PAID");
            playerCardRepository.save(card);
            Long cardUserId = player.getUser() != null ? player.getUser().getId() : null;
            events.publishEvent(PlayerCardIssued.of(
                    card.getId(), player.getId(), cardUserId,
                    card.getCardNumber(), "PAID"));
        });

        log.info("[MEMBERSHIP] Player {} activated after payment", playerId);
    }

    // ─── Coach Membership ───────────────────────────────────────

    /**
     * Get all teams a coach belongs to.
     */
    public List<Map<String, Object>> getCoachTeams(String email) {
        User user = userService.findByEmail(email);
        List<TeamStaff> staffEntries = teamStaffRepository.findByUserId(user.getId());
        return staffEntries.stream()
                .filter(s -> "ACTIVE".equals(s.getStatus()))
                .map(s -> {
                    var scopes = coachDivisionScopeRepository.findByTeamStaffId(s.getId());
                    return Map.<String, Object>of(
                            "teamStaffId", s.getId(),
                            "teamId", s.getTeam().getId(),
                            "teamName", s.getTeam().getName(),
                            "role", s.getRole().name(),
                            "status", s.getStatus(),
                            "managedDivisions", scopes.stream()
                                    .map(sc -> Map.of("id", sc.getDivision().getId(), "name", sc.getDivision().getName()))
                                    .collect(Collectors.toList())
                    );
                }).collect(Collectors.toList());
    }

    /**
     * Create a pending coach membership for a team.
     */
    @Transactional
    public TeamStaff joinTeamAsCoach(Long userId, Long teamId, TeamStaffRole role, List<Long> divisionIds) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new RuntimeException("User not found"));
        Team team = teamRepository.findById(teamId)
                .orElseThrow(() -> new RuntimeException("Team not found"));

        if (user.getAccountType() == AccountType.PLAYER) {
            throw new IllegalStateException("Player accounts cannot join teams as coaches.");
        }

        // Check if already staff on this team
        var existing = teamStaffRepository.findByUserIdAndTeamId(userId, teamId);
        if (existing.isPresent()) {
            throw new IllegalStateException("Already staff on this team");
        }

        TeamStaff staff = teamStaffRepository.save(TeamStaff.builder()
                .user(user)
                .team(team)
                .role(role)
                .status("PENDING_APPROVAL")
                .build());

        // Set division scope
        for (Long divId : divisionIds) {
            TeamDivision div = teamDivisionRepository.findById(divId)
                    .orElseThrow(() -> new RuntimeException("Division not found: " + divId));
            coachDivisionScopeRepository.save(CoachDivisionScope.builder()
                    .teamStaff(staff)
                    .division(div)
                    .build());
        }

        // RFC B1: audit + head-coach notification handled by listeners.
        events.publishEvent(CoachInvited.of(
                staff.getId(), user.getId(), user.getEmail(),
                team.getId(), team.getName(),
                role == null ? null : role.name(),
                divisionIds,
                null /* invitedByUserId — join-request flow has no inviter */));
        return staff;
    }

    /**
     * Head coach approves a pending coach membership.
     */
    @Transactional
    public void approveCoachMembership(Long teamStaffId, Long approverUserId) {
        User approver = requireUser(approverUserId);
        TeamStaff staff = teamStaffRepository.findById(teamStaffId)
                .orElseThrow(() -> new RuntimeException("Staff record not found"));
        if (!"PENDING_APPROVAL".equals(staff.getStatus())) {
            throw new IllegalStateException("Staff is not pending approval");
        }
        requireMembershipManager(approver, staff.getTeam().getId());

        staff.setStatus("ACTIVE");
        staff.setApprovedByUserId(approverUserId);
        teamStaffRepository.save(staff);

        auditService.logAction("TEAM_STAFF", teamStaffId, "MEMBERSHIP_APPROVED", null, null,
                "Coach membership approved by user " + approverUserId);
    }

    // ─── Division Management ────────────────────────────────────

    /**
     * Create a new division with auto-generated invite codes.
     */
    @Transactional
    public TeamDivision createDivision(Long teamId, String name, String nameFr) {
        Team team = teamRepository.findById(teamId)
                .orElseThrow(() -> new RuntimeException("Team not found"));

        TeamDivision div = TeamDivision.builder()
                .team(team)
                .name(name)
                .nameFr(nameFr)
                .status("ACTIVE")
                .build();
        div.generateInviteCodes(team.getTeamTag());

        div = teamDivisionRepository.save(div);
        log.info("[DIVISION] Created: {} for team {} (playerCode={}, coachCode={})",
                name, team.getName(), div.getPlayerInviteCode(), div.getCoachInviteCode());
        return div;
    }

    /**
     * Get all divisions for a team.
     */
    public List<TeamDivision> getTeamDivisions(Long teamId) {
        return teamDivisionRepository.findByTeamIdAndStatus(teamId, "ACTIVE");
    }

    /**
     * Get divisions a coach can manage (based on their scope).
     */
    public List<TeamDivision> getManagedDivisions(Long actorUserId, Long teamStaffId) {
        User actor = requireUser(actorUserId);
        TeamStaff staff = teamStaffRepository.findById(teamStaffId)
                .orElseThrow(() -> new RuntimeException("Staff not found"));
        requireTeamViewer(actor, staff.getTeam().getId());

        return coachDivisionScopeRepository.findByTeamStaffId(teamStaffId)
                .stream()
                .map(CoachDivisionScope::getDivision)
                .collect(Collectors.toList());
    }

    /**
     * Get coaches assigned to manage a specific division.
     */
    public List<Map<String, Object>> getCoachesForDivision(Long divisionId) {
        return coachDivisionScopeRepository.findByDivisionId(divisionId)
                .stream()
                .map(scope -> {
                    TeamStaff staff = scope.getTeamStaff();
                    User user = staff.getUser();
                    Map<String, Object> m = new java.util.LinkedHashMap<>();
                    m.put("staffId", staff.getId());
                    m.put("name", user != null ? user.getFirstName() + " " + user.getLastName() : "Unknown");
                    m.put("role", staff.getRole() != null ? staff.getRole().name() : "COACH");
                    return m;
                })
                .collect(Collectors.toList());
    }

    /**
     * Replace the set of divisions a coach manages.
     */
    @Transactional
    public List<TeamDivision> updateManagedDivisions(Long actorUserId, Long teamStaffId, List<Long> divisionIds) {
        User actor = requireUser(actorUserId);
        TeamStaff staff = teamStaffRepository.findById(teamStaffId)
                .orElseThrow(() -> new RuntimeException("Staff not found"));
        requireDivisionScopeManager(actor, staff.getTeam().getId());

        coachDivisionScopeRepository.deleteByTeamStaffId(teamStaffId);
        coachDivisionScopeRepository.flush();

        for (Long divId : divisionIds) {
            TeamDivision div = requireDivisionOnTeam(divId, staff.getTeam().getId());
            coachDivisionScopeRepository.save(CoachDivisionScope.builder()
                    .teamStaff(staff)
                    .division(div)
                    .build());
        }

        log.info("[DIVISION_SCOPE] Updated managed divisions for teamStaff {} -> {}", teamStaffId, divisionIds);
        return getManagedDivisions(actorUserId, teamStaffId);
    }

    /**
     * Regenerate invite codes for a division. Only HEAD_COACH can do this.
     */
    @Transactional
    public void regenerateDivisionInviteCodes(Long divisionId, String coachEmail) {
        User user = userService.findByEmail(coachEmail);
        TeamDivision div = teamDivisionRepository.findById(divisionId)
                .orElseThrow(() -> new RuntimeException("Division not found"));
        TeamStaff staff = teamStaffRepository.findByUserId(user.getId())
                .stream()
                .filter(s -> s.getTeam().getId().equals(div.getTeam().getId()))
                .findFirst()
                .orElseThrow(() -> new RuntimeException("You are not staff on this team"));
        if (staff.getRole() != TeamStaffRole.HEAD_COACH) {
            throw new IllegalStateException("Only the Head Coach can regenerate invite codes");
        }
        div.generateInviteCodes(div.getTeam().getTeamTag());
        div.setPlayerCodeUseCount(0);
        div.setCoachCodeUseCount(0);
        teamDivisionRepository.save(div);
        log.info("[DIVISION] Regenerated invite codes for {} (team {})", div.getName(), div.getTeam().getName());
    }

    /**
     * Delete a division: removes all player assignments and coach scopes,
     * then deletes the division itself. Only HEAD_COACH can delete.
     */
    @Transactional
    public void deleteDivision(Long teamId, Long divisionId, Long actorUserId) {
        User actor = requireUser(actorUserId);
        TeamDivision division = requireDivisionOnTeam(divisionId, teamId);

        // Only HEAD_COACH can delete divisions
        TeamStaff staff = teamStaffRepository.findByUserIdAndTeamId(actor.getId(), teamId)
                .filter(s -> "ACTIVE".equals(s.getStatus()))
                .orElseThrow(() -> new AccessDeniedException("You are not authorized to manage this team"));
        if (staff.getRole() != TeamStaffRole.HEAD_COACH) {
            throw new AccessDeniedException("Only the Head Coach can delete divisions");
        }

        // Remove all player assignments for this division
        playerDivisionAssignmentRepository.deleteByDivisionId(divisionId);
        // Remove all coach scopes for this division
        coachDivisionScopeRepository.deleteByDivisionId(divisionId);
        // Delete the division
        teamDivisionRepository.delete(division);

        auditService.logAction("TEAM_DIVISIONS", divisionId, "DIVISION_DELETED", null, null,
                "Division " + division.getName() + " deleted from team " + teamId + " by user " + actorUserId);
        log.info("[DIVISION] Deleted division {} ({}) from team {}", divisionId, division.getName(), teamId);
    }

    /**
     * Check if a coach has access to a specific division.
     */
    public boolean coachHasDivisionAccess(Long teamStaffId, Long divisionId) {
        // Head coaches always have access
        TeamStaff staff = teamStaffRepository.findById(teamStaffId).orElse(null);
        if (staff != null && staff.getRole() == TeamStaffRole.HEAD_COACH) {
            return true;
        }
        return coachDivisionScopeRepository.existsByTeamStaffIdAndDivisionId(teamStaffId, divisionId);
    }

    /**
     * Get players in a specific division.
     */
    public List<Player> getPlayersInDivision(Long divisionId) {
        var assignments = playerDivisionAssignmentRepository.findByDivisionId(divisionId);
        return assignments.stream()
                .filter(a -> a.getStatus() == DivisionAssignmentStatus.ACTIVE)
                .map(PlayerDivisionAssignment::getPlayer)
                .collect(Collectors.toList());
    }

    // ─── Helper ─────────────────────────────────────────────────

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

    /**
     * Reassign a player to a different division.
     * Deactivates current assignments and creates a new ACTIVE one.
     */
    @Transactional
    public void reassignPlayerDivision(Long playerId, Long divisionId, Long actorUserId) {
        User actor = requireUser(actorUserId);
        Player player = playerRepository.findById(playerId)
                .orElseThrow(() -> new RuntimeException("Player not found"));
        if (player.getTeam() == null) {
            throw new IllegalStateException("Player is not currently assigned to a team");
        }

        TeamDivision div = requireDivisionOnTeam(divisionId, player.getTeam().getId());
        requireDivisionAssignmentAccess(actor, player.getTeam().getId(), div.getId());

        // Deactivate all existing assignments
        var existing = playerDivisionAssignmentRepository.findByPlayerId(playerId);
        existing.forEach(da -> da.setStatus(DivisionAssignmentStatus.REMOVED));
        playerDivisionAssignmentRepository.saveAll(existing);

        // Create new active assignment
        playerDivisionAssignmentRepository.save(PlayerDivisionAssignment.builder()
                .player(player)
                .division(div)
                .status(DivisionAssignmentStatus.ACTIVE)
                .build());

        log.info("[DIVISION] Reassigned player {} to division {}", playerId, div.getName());
    }

    /**
     * Resolves an authenticated principal email to its User entity.
     * Used by MembershipController to avoid direct repository calls (#270).
     */
    public User getUserByEmail(String email) {
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new UserNotFoundException("User not found"));
    }

    /**
     * Looks up the TeamStaff record for a user on a given team.
     * Used by MembershipController#getManagedDivisions and
     * #updateManagedDivisions to avoid direct teamStaffRepository calls (#270).
     */
    public TeamStaff getTeamStaffByUserIdAndTeamId(Long userId, Long teamId) {
        return teamStaffRepository.findByUserIdAndTeamId(userId, teamId)
                .orElseThrow(() -> new RuntimeException("Not staff on this team"));
    }

    /**
     * Returns the player card data for a user on a given team, formatted for
     * the player-card endpoint. Replaces direct playerRepository +
     * playerCardRepository block in MembershipController#getPlayerCard
     * (Wave 3 controller-hygiene, #270).
     */
    public Map<String, Object> getPlayerCardData(String email, Long teamId) {
        User user = getUserByEmail(email);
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

    private User requireUser(Long userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new RuntimeException("User not found"));
    }

    private void requireTeamViewer(User actor, Long teamId) {
        if (actor.getRole() == UserRole.ADMIN) {
            return;
        }
        requireActiveStaff(actor, teamId);
    }

    private void requireMembershipManager(User actor, Long teamId) {
        if (actor.getRole() == UserRole.ADMIN) {
            return;
        }

        TeamStaff staff = requireActiveStaff(actor, teamId);
        if (staff.getRole() != TeamStaffRole.HEAD_COACH && staff.getRole() != TeamStaffRole.TEAM_MANAGER) {
            throw new AccessDeniedException("Only head coaches or team managers can approve team memberships");
        }
    }

    private void requireDivisionScopeManager(User actor, Long teamId) {
        if (actor.getRole() == UserRole.ADMIN) {
            return;
        }

        TeamStaff staff = requireActiveStaff(actor, teamId);
        if (staff.getRole() != TeamStaffRole.HEAD_COACH && staff.getRole() != TeamStaffRole.TEAM_MANAGER) {
            throw new AccessDeniedException("Only head coaches or team managers can update division assignments");
        }
    }

    private void requireDivisionAssignmentAccess(User actor, Long teamId, Long divisionId) {
        if (actor.getRole() == UserRole.ADMIN) {
            return;
        }

        TeamStaff staff = requireActiveStaff(actor, teamId);
        if (staff.getRole() == TeamStaffRole.HEAD_COACH || staff.getRole() == TeamStaffRole.TEAM_MANAGER) {
            return;
        }
        if (!coachHasDivisionAccess(staff.getId(), divisionId)) {
            throw new AccessDeniedException("You are not authorized to manage this division");
        }
    }

    private TeamStaff requireActiveStaff(User actor, Long teamId) {
        return teamStaffRepository.findByUserIdAndTeamId(actor.getId(), teamId)
                .filter(staff -> "ACTIVE".equals(staff.getStatus()))
                .orElseThrow(() -> new AccessDeniedException("You are not authorized to manage this team"));
    }

    private TeamDivision requireDivisionOnTeam(Long divisionId, Long teamId) {
        TeamDivision division = teamDivisionRepository.findById(divisionId)
                .orElseThrow(() -> new RuntimeException("Division not found: " + divisionId));
        if (!division.getTeam().getId().equals(teamId)) {
            throw new IllegalArgumentException("Division does not belong to this team");
        }
        return division;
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
