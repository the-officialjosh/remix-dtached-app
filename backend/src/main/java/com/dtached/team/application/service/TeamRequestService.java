package com.dtached.team.application.service;


import com.dtached.player.infrastructure.repository.PlayerDivisionAssignmentRepository;
import com.dtached.player.infrastructure.repository.PlayerRepository;
import com.dtached.audit.infrastructure.repository.RosterMovementRepository;
import com.dtached.team.infrastructure.repository.TeamRequestRepository;
import com.dtached.team.infrastructure.repository.TeamStaffRepository;
import com.dtached.audit.infrastructure.repository.RosterMovementRepository;
import com.dtached.player.domain.entity.Player;
import com.dtached.team.domain.entity.Team;
import com.dtached.team.domain.entity.TeamRequest;
import com.dtached.team.domain.entity.TeamStaff;
import com.dtached.auth.domain.entity.User;
import com.dtached.audit.domain.entity.RosterMovement;
import com.dtached.shared.domain.enums.DivisionAssignmentStatus;
import com.dtached.shared.domain.enums.TeamStaffRole;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import com.dtached.auth.application.service.UserService;
import com.dtached.team.infrastructure.repository.TeamRequestRepository;
import com.dtached.team.infrastructure.repository.TeamStaffRepository;
import com.dtached.notification.application.service.NotificationService;
import com.dtached.player.infrastructure.repository.PlayerDivisionAssignmentRepository;
import com.dtached.player.infrastructure.repository.PlayerRepository;

@Service
@RequiredArgsConstructor
public class TeamRequestService {

    private final TeamRequestRepository teamRequestRepository;
    private final TeamStaffRepository teamStaffRepository;
    private final PlayerRepository playerRepository;
    private final PlayerDivisionAssignmentRepository playerDivisionAssignmentRepository;
    private final UserService userService;
    private final NotificationService notificationService;
    private final RosterMovementRepository rosterMovementRepository;

    /**
     * Coach sends a request to a free-agent player (secondary channel).
     */
    @Transactional
    public TeamRequest sendRequest(String coachEmail, Long playerId) {
        User coach = userService.findByEmail(coachEmail);

        TeamStaff staff = teamStaffRepository.findByUserId(coach.getId())
                .stream().findFirst()
                .orElseThrow(() -> new RuntimeException("You are not on any team's staff"));

        Team team = staff.getTeam();

        // Check roster lock
        if (Boolean.TRUE.equals(team.getRosterLocked())) {
            throw new IllegalStateException("Your roster is locked. Unlock it before recruiting.");
        }

        Player player = playerRepository.findById(playerId)
                .orElseThrow(() -> new RuntimeException("Player not found"));

        if (!"FREE_AGENT".equals(player.getStatus())) {
            throw new IllegalStateException("Player is already on a team");
        }

        return teamRequestRepository.save(TeamRequest.builder()
                .team(team)
                .player(player)
                .direction("TEAM_TO_PLAYER")
                .status("PENDING")
                .build());
    }

    // ---- Player-facing methods ----

    /**
     * Player views incoming requests (from coaches).
     */
    public List<TeamRequest> getPlayerRequests(String email) {
        User user = userService.findByEmail(email);

        Player player = playerRepository.findFirstByUserId(user.getId())
                .orElseThrow(() -> new RuntimeException("No player profile"));

        return teamRequestRepository.findByPlayerIdAndStatus(player.getId(), "PENDING");
    }

    /**
     * Player accepts a coach-initiated team request — joins the team.
     */
    @Transactional
    public void acceptRequest(String email, Long requestId) {
        User user = userService.findByEmail(email);

        Player player = playerRepository.findFirstByUserId(user.getId())
                .orElseThrow(() -> new RuntimeException("No player profile"));

        TeamRequest request = teamRequestRepository.findById(requestId)
                .orElseThrow(() -> new RuntimeException("Request not found"));

        if (!request.getPlayer().getId().equals(player.getId())) {
            throw new IllegalStateException("This request is not for you");
        }

        // Check roster lock
        if (Boolean.TRUE.equals(request.getTeam().getRosterLocked())) {
            throw new IllegalStateException("This team's roster is locked");
        }

        // Accept: join team
        request.getTeam().addPlayer(player);
        playerRepository.save(player);

        request.setStatus("ACCEPTED");
        teamRequestRepository.save(request);

        // Reject all other pending requests for this player
        teamRequestRepository.findByPlayerIdAndStatus(player.getId(), "PENDING")
                .forEach(r -> {
                    r.setStatus("REJECTED");
                    teamRequestRepository.save(r);
                });

        // Audit trail
        rosterMovementRepository.save(RosterMovement.builder()
                .playerId(player.getId())
                .playerName(player.getFirstName() + " " + player.getLastName())
                .teamId(request.getTeam().getId())
                .teamName(request.getTeam().getName())
                .movementType("JOIN")
                .source("COACH_REQUEST")
                .notes("Player accepted coach-initiated team request")
                .build());
    }

    /**
     * Player rejects a team request.
     */
    @Transactional
    public void rejectRequest(String email, Long requestId) {
        User user = userService.findByEmail(email);

        Player player = playerRepository.findFirstByUserId(user.getId())
                .orElseThrow(() -> new RuntimeException("No player profile"));

        TeamRequest request = teamRequestRepository.findById(requestId)
                .orElseThrow(() -> new RuntimeException("Request not found"));

        if (!request.getPlayer().getId().equals(player.getId())) {
            throw new IllegalStateException("This request is not for you");
        }

        request.setStatus("REJECTED");
        teamRequestRepository.save(request);
    }

    // ---- Coach-facing methods (for invite code join approvals) ----

    /**
     * Coach views pending join requests for their team (from invite codes).
     * Enriched with division info for each player.
     */
    public List<Map<String, Object>> getCoachPendingRequests(String coachEmail) {
        User coach = userService.findByEmail(coachEmail);

        TeamStaff staff = teamStaffRepository.findByUserId(coach.getId())
                .stream().findFirst()
                .orElseThrow(() -> new RuntimeException("You are not on any team's staff"));

        List<TeamRequest> requests = teamRequestRepository.findByTeamIdAndStatus(staff.getTeam().getId(), "PENDING");

        return requests.stream().map(req -> {
            Player player = req.getPlayer();
            // Get division names for this player
            List<String> divisionNames = playerDivisionAssignmentRepository
                    .findByPlayerId(player.getId())
                    .stream()
                    .filter(da -> da.getStatus() == DivisionAssignmentStatus.PENDING
                            || da.getStatus() == DivisionAssignmentStatus.ACTIVE)
                    .map(da -> da.getDivision().getName())
                    .collect(Collectors.toList());

            Map<String, Object> result = new java.util.HashMap<>();
            result.put("id", req.getId());
            result.put("userName", player.getFirstName() + " " + player.getLastName());
            result.put("userEmail", player.getUser() != null ? player.getUser().getEmail() : "");
            result.put("requestType", req.getRequestType());
            result.put("direction", req.getDirection());
            result.put("status", req.getStatus());
            result.put("createdAt", req.getCreatedAt().toString());
            result.put("divisions", divisionNames);
            result.put("position", player.getTeamPosition() != null ? player.getTeamPosition() : "");
            return result;
        }).collect(Collectors.toList());
    }

    /**
     * Head Coach approves a join request — player joins the team.
     * Only HEAD_COACH can approve.
     */
    @Transactional
    public void coachApproveRequest(String coachEmail, Long requestId) {
        User coach = userService.findByEmail(coachEmail);

        TeamStaff staff = teamStaffRepository.findByUserId(coach.getId())
                .stream().findFirst()
                .orElseThrow(() -> new RuntimeException("You are not on any team's staff"));

        if (staff.getRole() != TeamStaffRole.HEAD_COACH) {
            throw new IllegalStateException("Only the Head Coach can approve join requests");
        }

        TeamRequest request = teamRequestRepository.findById(requestId)
                .orElseThrow(() -> new RuntimeException("Request not found"));

        // Ensure this request is for the coach's team
        if (!request.getTeam().getId().equals(staff.getTeam().getId())) {
            throw new IllegalStateException("This request is not for your team");
        }

        Player player = request.getPlayer();

        // Set player onto team
        request.getTeam().addPlayer(player);
        playerRepository.save(player);

        request.setStatus("ACCEPTED");
        teamRequestRepository.save(request);

        // Reject all other pending requests for this player
        teamRequestRepository.findByPlayerIdAndStatus(player.getId(), "PENDING")
                .forEach(r -> {
                    r.setStatus("REJECTED");
                    teamRequestRepository.save(r);
                });

        // Notify the player they've been approved
        if (player.getUser() != null) {
            notificationService.send(
                    player.getUser().getId(), "TEAM_JOIN",
                    "Welcome to " + request.getTeam().getName() + "!",
                    "Your join request has been approved. You are now on the roster of " + request.getTeam().getName() + ".",
                    null);
        }

        // Audit trail
        rosterMovementRepository.save(RosterMovement.builder()
                .playerId(player.getId())
                .playerName(player.getFirstName() + " " + player.getLastName())
                .teamId(request.getTeam().getId())
                .teamName(request.getTeam().getName())
                .movementType("JOIN")
                .source("INVITE_CODE")
                .performedByUserId(coach.getId())
                .performedByName(coach.getFirstName() + " " + coach.getLastName())
                .notes("Coach approved player join request via invite code")
                .build());
    }

    /**
     * Head Coach rejects a join request. Only HEAD_COACH can reject.
     */
    @Transactional
    public void coachRejectRequest(String coachEmail, Long requestId) {
        User coach = userService.findByEmail(coachEmail);

        TeamStaff staff = teamStaffRepository.findByUserId(coach.getId())
                .stream().findFirst()
                .orElseThrow(() -> new RuntimeException("You are not on any team's staff"));

        if (staff.getRole() != TeamStaffRole.HEAD_COACH) {
            throw new IllegalStateException("Only the Head Coach can reject join requests");
        }

        TeamRequest request = teamRequestRepository.findById(requestId)
                .orElseThrow(() -> new RuntimeException("Request not found"));

        if (!request.getTeam().getId().equals(staff.getTeam().getId())) {
            throw new IllegalStateException("This request is not for your team");
        }

        request.setStatus("REJECTED");
        teamRequestRepository.save(request);

        // Notify the player their request was declined
        if (request.getPlayer() != null && request.getPlayer().getUser() != null) {
            notificationService.send(
                    request.getPlayer().getUser().getId(), "TEAM_REQUEST",
                    "Join request declined",
                    "Your request to join " + request.getTeam().getName() + " has been declined.",
                    null);
        }
    }
}

