package com.dtached.dtached.service;

import com.dtached.dtached.dto.PlayerDTO;
import com.dtached.dtached.dto.PlayerRegistrationRequest;
import com.dtached.dtached.dto.PlayerSummaryDTO;
import com.dtached.dtached.dto.TeamDTO;
import com.dtached.dtached.mapper.PlayerMapper;
import com.dtached.dtached.model.Player;
import com.dtached.dtached.model.ReleaseRecord;
import com.dtached.dtached.model.RosterMovement;
import com.dtached.dtached.model.Team;
import com.dtached.dtached.model.User;
import com.dtached.dtached.model.enums.DivisionAssignmentStatus;
import com.dtached.dtached.repository.PlayerDivisionAssignmentRepository;
import com.dtached.dtached.repository.PlayerRepository;
import com.dtached.dtached.repository.ReleaseRecordRepository;
import com.dtached.dtached.repository.RosterMovementRepository;
import com.dtached.dtached.repository.TeamRepository;
import com.dtached.dtached.repository.TeamRequestRepository;
import com.dtached.dtached.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class PlayerService {

    private final PlayerRepository playerRepository;
    private final ReleaseRecordRepository releaseRecordRepository;
    private final RosterMovementRepository rosterMovementRepository;
    private final NotificationService notificationService;
    private final PlayerMapper playerMapper;
    private final UserRepository userRepository;
    private final TeamRepository teamRepository;
    private final TeamRequestRepository teamRequestRepository;
    private final TeamService teamService;
    private final PlayerDivisionAssignmentRepository playerDivisionAssignmentRepository;

    @Transactional
    public PlayerDTO registerPlayer(String email, PlayerRegistrationRequest request) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new RuntimeException("User not found"));

        // Check if user already has a player profile
        if (playerRepository.findFirstByUserId(user.getId()).isPresent()) {
            throw new IllegalStateException("You already have a player profile");
        }

        Player.PlayerBuilder builder = Player.builder()
                .user(user)
                .firstName(request.getFirstName().trim())
                .lastName(request.getLastName().trim())
                .dob(request.getDob())
                .gender(request.getGender())
                .position(request.getPosition())
                .height(request.getHeight())
                .weight(request.getWeight())
                .city(request.getCity())
                .provinceState(request.getProvince())
                .eventType(request.getEventType())
                .planPackage(request.getPlanPackage())
                .jerseySize(request.getJerseySize())
                .shortsSize(request.getShortsSize())
                .status("FREE_AGENT");

        // Auto-generate permanent player tag
        String playerTag = com.dtached.dtached.util.TagGenerator.generate();
        builder.playerTag(playerTag);

        Player player = playerRepository.save(builder.build());

        // If invite code provided, create a PENDING join request (admin must approve)
        if (request.getInviteCode() != null && !request.getInviteCode().isBlank()) {
            Team team = teamRepository.findByInviteCode(request.getInviteCode().trim().toUpperCase())
                    .orElseThrow(() -> new IllegalArgumentException("Invalid invite code"));

            if (!"APPROVED".equals(team.getStatus())) {
                throw new IllegalStateException("This team is not accepting players");
            }

            // Check roster lock
            if (Boolean.TRUE.equals(team.getRosterLocked())) {
                throw new IllegalStateException("This team's roster is locked");
            }

            com.dtached.dtached.model.TeamRequest joinRequest = com.dtached.dtached.model.TeamRequest.builder()
                    .team(team)
                    .player(player)
                    .direction("PLAYER_TO_TEAM")
                    .requestType("JOIN")
                    .status("PENDING")
                    .build();

            teamRequestRepository.save(joinRequest);
        }

        return playerMapper.toDTO(player);
    }

    public PlayerDTO getMyPlayer(String email) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new RuntimeException("User not found"));

        Player player = playerRepository.findFirstByUserId(user.getId())
                .orElseThrow(() -> new RuntimeException("No player profile found. Register as a player first."));

        PlayerDTO dto = playerMapper.toDTO(player);

        // Enrich with active division name
        var assignments = playerDivisionAssignmentRepository.findByPlayerIdAndStatus(
                player.getId(), DivisionAssignmentStatus.ACTIVE);
        if (!assignments.isEmpty()) {
            dto.setDivisionName(assignments.get(0).getDivision().getName());
        }

        return dto;
    }

    /**
     * Get the authenticated player's own team details (with roster + divisions).
     * Returns null if the player is not on a team.
     * Roster is filtered to only include players in the same division(s) as the requesting player.
     */
    public TeamDTO getMyTeam(String email) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new RuntimeException("User not found"));
        Player player = playerRepository.findFirstByUserId(user.getId())
                .orElseThrow(() -> new RuntimeException("No player profile found"));
        if (player.getTeam() == null) return null;

        TeamDTO dto = teamService.getTeamWithRoster(player.getTeam());

        // Get the requesting player's active division names
        var myAssignments = playerDivisionAssignmentRepository.findByPlayerIdAndStatus(
                player.getId(), DivisionAssignmentStatus.ACTIVE);
        if (!myAssignments.isEmpty() && dto.getRoster() != null) {
            Set<String> myDivisions = myAssignments.stream()
                    .map(a -> a.getDivision().getName())
                    .collect(Collectors.toSet());

            // Filter roster: keep only players in the same division(s)
            List<PlayerDTO> filtered = dto.getRoster().stream()
                    .filter(p -> p.getDivisionName() != null && myDivisions.contains(p.getDivisionName()))
                    .collect(Collectors.toList());
            dto.setRoster(filtered);
        }

        return dto;
    }

    public PlayerDTO getPlayerByTag(String tag) {
        Player player = playerRepository.findByPlayerTag(tag.trim().toUpperCase())
                .orElseThrow(() -> new RuntimeException("No player found with tag: " + tag));
        return playerMapper.toDTO(player);
    }

    public List<PlayerSummaryDTO> getFreeAgents(String position, boolean includeUnverified) {
        List<Player> agents;
        if (includeUnverified) {
            // Include ALL free agents regardless of verification status
            if (position != null && !position.isBlank()) {
                agents = playerRepository.findByStatusAndPosition("FREE_AGENT", position.toUpperCase());
            } else {
                agents = playerRepository.findByStatus("FREE_AGENT");
            }
        } else {
            // Only verified + open to offers + visible to coaches (default behavior)
            if (position != null && !position.isBlank()) {
                agents = playerRepository.findByStatusAndIsVerifiedAndOpenToOffersAndFreeAgentVisibleAndPosition(
                        "FREE_AGENT", true, true, true, position.toUpperCase());
            } else {
                agents = playerRepository.findByStatusAndIsVerifiedAndOpenToOffersAndFreeAgentVisible(
                        "FREE_AGENT", true, true, true);
            }
        }

        // Filter: only show players who have opted into free agent visibility AND have no team
        agents = agents.stream()
                .filter(p -> Boolean.TRUE.equals(p.getFreeAgentVisible()) && p.getTeam() == null)
                .collect(Collectors.toList());

        return agents.stream()
                .map(p -> PlayerSummaryDTO.builder()
                        .id(p.getId())
                        .firstName(p.getFirstName())
                        .lastName(p.getLastName())
                        .position(p.getPosition())
                        .height(p.getHeight())
                        .weight(p.getWeight())
                        .city(p.getCity())
                        .province(p.getProvinceState())
                        .photoUrl(p.getPhotoUrl())
                        .build())
                .collect(Collectors.toList());
    }

    /**
     * Verify a player's identity. Admin can verify any player by ID.
     * A player can verify themselves (playerId = null → uses own profile).
     */
    @Transactional
    public void verifyPlayer(String email, Long playerId) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new RuntimeException("User not found"));

        Player player;
        if (playerId != null) {
            // Admin verifying a specific player
            player = playerRepository.findById(playerId)
                    .orElseThrow(() -> new RuntimeException("Player not found"));
        } else {
            // Self-verification
            player = playerRepository.findFirstByUserId(user.getId())
                    .orElseThrow(() -> new RuntimeException("No player profile found"));
        }

        player.setIsVerified(true);
        playerRepository.save(player);
    }

    /**
     * Toggle free agent visibility on the market.
     * Only allowed if verified and not on a team.
     */
    @Transactional
    public boolean toggleFreeAgentVisibility(String email) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new RuntimeException("User not found"));

        Player player = playerRepository.findFirstByUserId(user.getId())
                .orElseThrow(() -> new RuntimeException("No player profile found"));

        if (!Boolean.TRUE.equals(player.getIsVerified())) {
            throw new IllegalStateException("Must be verified to toggle market visibility");
        }

        if (player.getTeam() != null) {
            throw new IllegalStateException("Cannot toggle free agent visibility while on a team");
        }

        boolean newState = !Boolean.TRUE.equals(player.getOpenToOffers());
        player.setOpenToOffers(newState);
        playerRepository.save(player);
        return newState;
    }

    /**
     * Set free agent visibility explicitly (true/false).
     * Any authenticated player can toggle their own visibility.
     */
    @Transactional
    public boolean setFreeAgentVisibility(String email, boolean visible) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new RuntimeException("User not found"));

        Player player = playerRepository.findFirstByUserId(user.getId())
                .orElseThrow(() -> new RuntimeException("No player profile found"));

        player.setFreeAgentVisible(visible);
        playerRepository.save(player);
        return visible;
    }

    /**
     * Release a player from the coach's team.
     * Creates an audit record and resets player state.
     */
    @Transactional
    public void releasePlayer(String staffEmail, Long playerId) {
        User staff = userRepository.findByEmail(staffEmail)
                .orElseThrow(() -> new RuntimeException("Staff user not found"));

        Player player = playerRepository.findById(playerId)
                .orElseThrow(() -> new RuntimeException("Player not found"));

        if (player.getTeam() == null) {
            throw new IllegalStateException("Player is not on any team");
        }

        // Verify the releasing staff member is on the SAME team
        boolean isStaffOnTeam = player.getTeam().getStaff().stream()
                .anyMatch(ts -> ts.getUser().getId().equals(staff.getId()));
        if (!isStaffOnTeam) {
            throw new IllegalStateException("You are not authorized to release players from this team");
        }

        // Create audit record
        ReleaseRecord record = ReleaseRecord.builder()
                .playerId(player.getId())
                .playerName(player.getFirstName() + " " + player.getLastName())
                .teamId(player.getTeam().getId())
                .teamName(player.getTeam().getName())
                .releasedByUserId(staff.getId())
                .releasedByName(staff.getFirstName() + " " + staff.getLastName())
                .reason("COACH_RELEASE")
                .build();
        releaseRecordRepository.save(record);

        // Reset player state — clear team-specific data
        String teamName = player.getTeam().getName();
        Long playerUserId = player.getUser() != null ? player.getUser().getId() : null;
        player.setTeam(null);
        player.setStatus("FREE_AGENT");
        player.setTeamPosition(null);
        player.setNumber(null);
        player.setOpenToOffers(false);
        player.setFreeAgentVisible(false);
        playerRepository.save(player);

        // Notify the player
        if (playerUserId != null) {
            notificationService.send(
                    playerUserId, "TEAM_LEAVE",
                    "You have been released from " + teamName,
                    staff.getFirstName() + " " + staff.getLastName() + " released you from " + teamName + ". You are now a free agent.",
                    null);
        }

        // Unified audit trail
        rosterMovementRepository.save(RosterMovement.builder()
                .playerId(player.getId())
                .playerName(player.getFirstName() + " " + player.getLastName())
                .teamId(record.getTeamId())
                .teamName(teamName)
                .movementType("RELEASE")
                .source("COACH_RELEASE")
                .performedByUserId(staff.getId())
                .performedByName(staff.getFirstName() + " " + staff.getLastName())
                .notes("Player released by staff member")
                .build());
    }

    /**
     * Update player's football profile.
     * Permission-split logic: Coach or Team Manager on the same team can edit certain fields.
     */
    @Transactional
    public void updateFootballProfile(String staffEmail, Long playerId, Map<String, String> data) {
        User staff = userRepository.findByEmail(staffEmail)
                .orElseThrow(() -> new RuntimeException("Staff user not found"));

        Player player = playerRepository.findById(playerId)
                .orElseThrow(() -> new RuntimeException("Player not found"));

        if (player.getTeam() == null) {
            throw new IllegalStateException("Player is not on a team");
        }
        
        // Ensure staff is on the SAME team
        boolean isStaffOnTeam = player.getTeam().getStaff().stream()
                .anyMatch(ts -> ts.getUser().getId().equals(staff.getId()));
                
        if (!isStaffOnTeam) {
            throw new IllegalStateException("You are not authorized to edit this player's profile");
        }

        // Apply changes
        if (data.containsKey("bio")) player.setBio(data.get("bio"));
        if (data.containsKey("position")) player.setTeamPosition(data.get("position"));
        if (data.containsKey("number")) {
            String numStr = data.get("number");
            if (numStr == null || numStr.isBlank()) {
                player.setNumber(null);
            } else {
                try {
                    player.setNumber(Integer.parseInt(numStr));
                } catch (NumberFormatException e) {
                    // ignore invalid number formatting
                }
            }
        }
        
        if (data.containsKey("height")) player.setHeight(data.get("height"));
        if (data.containsKey("weight")) player.setWeight(data.get("weight"));
        
        if (data.containsKey("jerseySize")) player.setJerseySize(data.get("jerseySize"));
        if (data.containsKey("shortsSize")) player.setShortsSize(data.get("shortsSize"));
        
        if (data.containsKey("schoolClub")) player.setSchoolClub(data.get("schoolClub"));
        if (data.containsKey("videoUrl")) player.setVideoUrl(data.get("videoUrl"));
        
        if (data.containsKey("openToOffers")) {
            player.setOpenToOffers(Boolean.parseBoolean(data.get("openToOffers")));
        }

        playerRepository.save(player);
    }
}
