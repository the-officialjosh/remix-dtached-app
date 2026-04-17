package com.dtached.service;

import com.dtached.exception.UserNotFoundException;
import com.dtached.model.*;
import com.dtached.model.enums.UserRole;
import com.dtached.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class MatchingService {

    private final PlayerInterestRepository interestRepo;
    private final PlayerRepository playerRepo;
    private final TeamRepository teamRepo;
    private final UserRepository userRepository;
    private final TeamStaffRepository teamStaffRepository;
    private final RosterMovementRepository rosterMovementRepo;

    /**
     * Coach expresses interest in a free agent.
     */
    @Transactional
    public PlayerInterest teamLikesPlayer(String coachEmail, Long teamId, Long playerId) {
        Team team = requireManagedTeam(coachEmail, teamId);
        Player player = playerRepo.findById(playerId)
                .orElseThrow(() -> new RuntimeException("Player not found"));

        if (!"FREE_AGENT".equals(player.getStatus())) {
            throw new IllegalStateException("Player is not a free agent");
        }

        if (!Boolean.TRUE.equals(player.getIsVerified())) {
            throw new IllegalStateException("Player is not verified — must have a Player Card");
        }

        // Check if interest already exists
        if (interestRepo.findByTeamIdAndPlayerIdAndDirection(teamId, playerId, "TEAM_TO_PLAYER").isPresent()) {
            throw new IllegalStateException("Interest already expressed");
        }

        PlayerInterest interest = PlayerInterest.builder()
                .team(team)
                .player(player)
                .direction("TEAM_TO_PLAYER")
                .status("PENDING")
                .build();

        interest = interestRepo.save(interest);

        // Check if this creates a mutual match
        checkAndMarkMutual(teamId, playerId);

        return interest;
    }

    /**
     * Player expresses interest in a team.
     */
    @Transactional
    public PlayerInterest playerLikesTeam(Long playerId, Long teamId) {
        Player player = playerRepo.findById(playerId)
                .orElseThrow(() -> new RuntimeException("Player not found"));
        Team team = teamRepo.findById(teamId)
                .orElseThrow(() -> new RuntimeException("Team not found"));

        if (!"FREE_AGENT".equals(player.getStatus())) {
            throw new IllegalStateException("Player is not a free agent");
        }

        if (!Boolean.TRUE.equals(player.getIsVerified())) {
            throw new IllegalStateException("Player is not verified — must have a Player Card");
        }

        if (interestRepo.findByTeamIdAndPlayerIdAndDirection(teamId, playerId, "PLAYER_TO_TEAM").isPresent()) {
            throw new IllegalStateException("Interest already expressed");
        }

        PlayerInterest interest = PlayerInterest.builder()
                .team(team)
                .player(player)
                .direction("PLAYER_TO_TEAM")
                .status("PENDING")
                .build();

        interest = interestRepo.save(interest);

        checkAndMarkMutual(teamId, playerId);

        return interest;
    }

    /**
     * If both sides have expressed interest, mark both as MATCHED.
     */
    private void checkAndMarkMutual(Long teamId, Long playerId) {
        var teamSide = interestRepo.findByTeamIdAndPlayerIdAndDirection(teamId, playerId, "TEAM_TO_PLAYER");
        var playerSide = interestRepo.findByTeamIdAndPlayerIdAndDirection(teamId, playerId, "PLAYER_TO_TEAM");

        if (teamSide.isPresent() && playerSide.isPresent()) {
            PlayerInterest t = teamSide.get();
            PlayerInterest p = playerSide.get();
            if ("PENDING".equals(t.getStatus()) && "PENDING".equals(p.getStatus())) {
                t.setStatus("MATCHED");
                p.setStatus("MATCHED");
                interestRepo.save(t);
                interestRepo.save(p);

                // Update player status
                Player player = playerRepo.findById(playerId).orElseThrow();
                player.setStatus("PENDING_MATCH");
                playerRepo.save(player);
            }
        }
    }

    /**
     * Admin approves a mutual match — player joins the team.
     */
    @Transactional
    public void adminApproveMatch(Long interestId) {
        PlayerInterest interest = interestRepo.findById(interestId)
                .orElseThrow(() -> new RuntimeException("Interest not found"));

        if (!"MATCHED".equals(interest.getStatus())) {
            throw new IllegalStateException("This interest is not a mutual match");
        }

        Player player = interest.getPlayer();
        Team team = interest.getTeam();

        // Assign player to team
        player.setTeam(team);
        player.setStatus("ON_TEAM");
        playerRepo.save(player);

        // Update both interest records
        var other = interestRepo.findByTeamIdAndPlayerIdAndDirection(
                team.getId(), player.getId(),
                "TEAM_TO_PLAYER".equals(interest.getDirection()) ? "PLAYER_TO_TEAM" : "TEAM_TO_PLAYER"
        );

        interest.setStatus("APPROVED");
        interestRepo.save(interest);
        other.ifPresent(o -> {
            o.setStatus("APPROVED");
            interestRepo.save(o);
        });

        // Audit trail
        rosterMovementRepo.save(RosterMovement.builder()
                .playerId(player.getId())
                .playerName(player.getFirstName() + " " + player.getLastName())
                .teamId(team.getId())
                .teamName(team.getName())
                .movementType("JOIN")
                .source("MATCH_APPROVAL")
                .notes("Admin approved mutual interest match")
                .build());
    }

    /**
     * Admin rejects a match.
     */
    @Transactional
    public void adminRejectMatch(Long interestId) {
        PlayerInterest interest = interestRepo.findById(interestId)
                .orElseThrow(() -> new RuntimeException("Interest not found"));

        Player player = interest.getPlayer();
        if ("PENDING_MATCH".equals(player.getStatus())) {
            player.setStatus("FREE_AGENT");
            playerRepo.save(player);
        }

        var other = interestRepo.findByTeamIdAndPlayerIdAndDirection(
                interest.getTeam().getId(), player.getId(),
                "TEAM_TO_PLAYER".equals(interest.getDirection()) ? "PLAYER_TO_TEAM" : "TEAM_TO_PLAYER"
        );

        interest.setStatus("REJECTED");
        interestRepo.save(interest);
        other.ifPresent(o -> {
            o.setStatus("REJECTED");
            interestRepo.save(o);
        });
    }

    /** Get all mutual matches for admin review */
    public List<PlayerInterest> getMutualMatches() {
        return interestRepo.findByStatus("MATCHED");
    }

    /** Get interests sent/received by a player */
    public List<PlayerInterest> getPlayerInterests(Long playerId) {
        return interestRepo.findByPlayerId(playerId);
    }

    /** Get interests sent by a team */
    public List<PlayerInterest> getTeamInterests(String coachEmail, Long teamId) {
        requireManagedTeam(coachEmail, teamId);
        return interestRepo.findByTeamId(teamId);
    }

    /**
     * Player expresses interest in a team, resolved from authenticated email.
     * Replaces the direct userRepository + playerRepository block in
     * MatchingController#playerLikesTeam (Wave 3 controller-hygiene, #270).
     */
    @Transactional
    public PlayerInterest playerLikesTeamByEmail(String email, Long teamId) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new UserNotFoundException("User not found"));
        Player player = playerRepo.findFirstByUserId(user.getId())
                .orElseThrow(() -> new RuntimeException("No player profile"));
        return playerLikesTeam(player.getId(), teamId);
    }

    /**
     * Get interests for the authenticated player, resolved from email.
     * Replaces the direct userRepository + playerRepository block in
     * MatchingController#getMyInterests (Wave 3 controller-hygiene, #270).
     */
    public List<PlayerInterest> getPlayerInterestsByEmail(String email) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new UserNotFoundException("User not found"));
        Player player = playerRepo.findFirstByUserId(user.getId())
                .orElseThrow(() -> new RuntimeException("No player profile"));
        return getPlayerInterests(player.getId());
    }

    private Team requireManagedTeam(String email, Long teamId) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new UserNotFoundException("User not found"));
        Team team = teamRepo.findById(teamId)
                .orElseThrow(() -> new RuntimeException("Team not found"));

        if (user.getRole() == UserRole.ADMIN) {
            return team;
        }

        return teamStaffRepository.findByUserIdAndTeamId(user.getId(), teamId)
                .filter(staff -> "ACTIVE".equals(staff.getStatus()))
                .map(TeamStaff::getTeam)
                .orElseThrow(() -> new AccessDeniedException("You are not authorized to manage this team"));
    }
}
