package com.dtached.player.application.service;

import com.dtached.player.api.response.PlayerDTO;
import com.dtached.registration.api.request.PlayerRegistrationRequest;
import com.dtached.player.api.response.PlayerSummaryDTO;
import com.dtached.team.api.response.TeamDTO;
import com.dtached.player.api.request.UpdateFootballProfileRequest;
import com.dtached.player.infrastructure.mapper.PlayerMapper;
import com.dtached.player.domain.entity.Player;
import com.dtached.audit.domain.entity.ReleaseRecord;
import com.dtached.audit.domain.entity.RosterMovement;
import com.dtached.team.domain.entity.Team;
import com.dtached.auth.domain.entity.User;
import com.dtached.shared.domain.enums.DivisionAssignmentStatus;
import com.dtached.player.infrastructure.repository.PlayerDivisionAssignmentRepository;
import com.dtached.player.infrastructure.repository.PlayerRepository;
import com.dtached.notification.port.NotificationPort;
import com.dtached.audit.infrastructure.repository.ReleaseRecordRepository;
import com.dtached.audit.infrastructure.repository.RosterMovementRepository;
import com.dtached.team.infrastructure.repository.TeamRepository;
import com.dtached.team.infrastructure.repository.TeamRequestRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

import java.util.Set;
import java.util.stream.Collectors;
import com.dtached.auth.application.service.UserService;
import com.dtached.team.application.service.TeamService;
import com.dtached.team.application.service.TransferService;
import com.dtached.team.infrastructure.mapper.StaffMapper;

@Service
@RequiredArgsConstructor
public class PlayerService {

    private final PlayerRepository playerRepository;
    private final ReleaseRecordRepository releaseRecordRepository;
    private final RosterMovementRepository rosterMovementRepository;
    private final NotificationPort notificationPort;
    private final PlayerMapper playerMapper;
    private final UserService userService;
    private final TeamRepository teamRepository;
    private final TeamRequestRepository teamRequestRepository;
    private final TeamService teamService;
    private final PlayerDivisionAssignmentRepository playerDivisionAssignmentRepository;

    @Transactional
    public PlayerDTO registerPlayer(String email, PlayerRegistrationRequest request) {
        User user = userService.findByEmail(email);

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
                .bio(request.getBio())
                .preferredCategory(request.getPreferredCategory())
                .number(request.getJerseyNumber())
                .photoUrl(request.getPhotoUrl())
                .playerPhotoUrl(request.getPlayerPhotoUrl())
                .videoUrl(request.getVideoUrl())
                .status("FREE_AGENT");

        // Auto-generate permanent player tag
        String playerTag = com.dtached.shared.util.TagGenerator.generate();
        builder.playerTag(playerTag);

        Player player = playerRepository.save(builder.build());

        // Players now join teams via division invite codes (InviteController).
        // The legacy team-level invite code join flow has been removed.

        return playerMapper.toDTO(player);
    }

    public PlayerDTO getMyPlayer(String email) {
        User user = userService.findByEmail(email);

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
        User user = userService.findByEmail(email);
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

        return playerMapper.toSummaryDTOList(agents);
    }

    /**
     * Verify a player's identity. Admin can verify any player by ID.
     * A player can verify themselves (playerId = null → uses own profile).
     */
    @Transactional
    public void verifyPlayer(String email, Long playerId) {
        User user = userService.findByEmail(email);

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
        User user = userService.findByEmail(email);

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
        User user = userService.findByEmail(email);

        Player player = playerRepository.findFirstByUserId(user.getId())
                .orElseThrow(() -> new RuntimeException("No player profile found"));

        player.setFreeAgentVisible(visible);
        playerRepository.save(player);
        return visible;
    }

    /**
     * Resolves a User email to the corresponding Player entity.
     * Single shared lookup used by DocuSignService and TransferService.
     */
    public Player findByUserEmail(String email) {
        User user = userService.findByEmail(email);
        return playerRepository.findFirstByUserId(user.getId())
                .orElseThrow(() -> new RuntimeException("No player profile found"));
    }

    /** Total player count — used by dashboard aggregations. */
    @Transactional(readOnly = true)
    public long countAll() {
        return playerRepository.count();
    }

    /** Count of unverified players — used by staff/admin dashboards. */
    @Transactional(readOnly = true)
    public long countUnverified() {
        return playerRepository.countByIsVerifiedFalse();
    }

    /** Count of players with a given status — used by dashboard aggregations. */
    @Transactional(readOnly = true)
    public long countByStatus(String status) {
        return playerRepository.countByStatus(status);
    }

    /**
     * Returns all player entities for staff/admin list views.
     * Callers map to their own DTO shape (e.g. StaffPlayerDTO via StaffMapper).
     */
    @Transactional(readOnly = true)
    public List<Player> findAll() {
        return playerRepository.findAll();
    }

    /**
     * Load a player entity by id — used by staff flows that need to attach
     * the player to another record (e.g. media association).
     */
    @Transactional(readOnly = true)
    public Player findById(Long playerId) {
        return playerRepository.findById(playerId)
                .orElseThrow(() -> new RuntimeException("Player not found"));
    }

    /**
     * Verify a player by id — idempotently sets isVerified=true.
     * Differs from {@link #verifyPlayer(String, Long)} which also performs
     * a user-email lookup; this variant is the staff endpoint's direct path.
     */
    @Transactional
    public void verifyPlayerById(Long playerId) {
        Player player = findById(playerId);
        player.setIsVerified(true);
        playerRepository.save(player);
    }

    /**
     * Release a player from the coach's team.
     * Creates an audit record and resets player state.
     */
    @Transactional
    public void releasePlayer(String staffEmail, Long playerId) {
        User staff = userService.findByEmail(staffEmail);

        Player player = playerRepository.findById(playerId)
                .orElseThrow(() -> new RuntimeException("Player not found"));

        // Auth check: release() will also throw if team is null, but we check first
        // so we can give a more specific "not authorized" error vs "not on a team".
        // Capture team-derived values before release() nulls the team reference.
        if (player.getTeam() == null) {
            throw new IllegalStateException("Player is not on any team");
        }

        // Verify the releasing staff member is on the SAME team
        boolean isStaffOnTeam = player.getTeam().getStaff().stream()
                .anyMatch(ts -> ts.getUser().getId().equals(staff.getId()));
        if (!isStaffOnTeam) {
            throw new IllegalStateException("You are not authorized to release players from this team");
        }

        // Capture team-derived values before release() nulls the team reference
        String teamName = player.getTeam().getName();
        Long teamId = player.getTeam().getId();
        Long playerUserId = player.getUser() != null ? player.getUser().getId() : null;

        // Create audit record
        ReleaseRecord record = ReleaseRecord.builder()
                .playerId(player.getId())
                .playerName(player.getFirstName() + " " + player.getLastName())
                .teamId(teamId)
                .teamName(teamName)
                .releasedByUserId(staff.getId())
                .releasedByName(staff.getFirstName() + " " + staff.getLastName())
                .reason("COACH_RELEASE")
                .build();
        releaseRecordRepository.save(record);

        // Delegate the full state transition to the entity — see Player.release()
        player.release();
        playerRepository.save(player);

        // Notify the player
        if (playerUserId != null) {
            notificationPort.send(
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
    public void updateFootballProfile(String staffEmail, Long playerId, UpdateFootballProfileRequest data) {
        User staff = userService.findByEmail(staffEmail);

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
        if (data.getBio() != null) player.setBio(data.getBio());
        if (data.getPosition() != null) player.setTeamPosition(data.getPosition());
        if (data.getNumber() != null) {
            if (data.getNumber().isBlank()) {
                player.setNumber(null);
            } else {
                try {
                    player.setNumber(Integer.parseInt(data.getNumber()));
                } catch (NumberFormatException e) {
                    // ignore invalid number formatting
                }
            }
        }

        if (data.getHeight() != null) player.setHeight(data.getHeight());
        if (data.getWeight() != null) player.setWeight(data.getWeight());

        if (data.getJerseySize() != null) player.setJerseySize(data.getJerseySize());
        if (data.getShortsSize() != null) player.setShortsSize(data.getShortsSize());

        if (data.getSchoolClub() != null) player.setSchoolClub(data.getSchoolClub());
        if (data.getVideoUrl() != null) player.setVideoUrl(data.getVideoUrl());

        if (data.getOpenToOffers() != null) {
            player.setOpenToOffers(Boolean.parseBoolean(data.getOpenToOffers()));
        }

        playerRepository.save(player);
    }

    /**
     * Set the authenticated player's active card tier (issue #582).
     *
     * <p>Server-side unlock validation — never trust the client. Each tier
     * has its own gate; throws {@link IllegalStateException} if the player
     * has not satisfied that tier's unlock condition.
     */
    @Transactional
    public PlayerDTO updateActiveCardTier(String email, Integer tier) {
        if (tier == null || tier < 1 || tier > 4) {
            throw new IllegalArgumentException("Tier must be 1..4");
        }
        User user = userService.findByEmail(email);
        Player player = playerRepository.findFirstByUserId(user.getId())
                .orElseThrow(() -> new RuntimeException("No player profile found"));

        switch (tier) {
            case 2 -> {
                if (!Boolean.TRUE.equals(user.getEmailConfirmed())) {
                    throw new IllegalStateException("Tier 2 requires a confirmed email");
                }
            }
            case 3 -> {
                if (player.getTeam() == null) {
                    throw new IllegalStateException("Tier 3 requires team membership");
                }
            }
            case 4 -> {
                int max = player.getMaxUnlockedCardTier() == null ? 1 : player.getMaxUnlockedCardTier();
                if (max < 4) {
                    throw new IllegalStateException("Tier 4 requires a card purchase");
                }
            }
            default -> { /* tier 1 always allowed */ }
        }

        player.setActiveCardTier(tier);
        playerRepository.save(player);
        return playerMapper.toDTO(player);
    }
}
