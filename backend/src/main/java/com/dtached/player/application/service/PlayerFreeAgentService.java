package com.dtached.player.application.service;

import com.dtached.shared.domain.enums.Division;
import com.dtached.audit.domain.entity.ReleaseRecord;
import com.dtached.audit.domain.entity.RosterMovement;
import com.dtached.audit.infrastructure.repository.ReleaseRecordRepository;
import com.dtached.audit.infrastructure.repository.RosterMovementRepository;
import com.dtached.auth.application.service.UserService;
import com.dtached.auth.domain.entity.User;
import com.dtached.notification.port.NotificationPort;
import com.dtached.player.api.response.PlayerSummaryDTO;
import com.dtached.player.domain.entity.Player;
import com.dtached.player.infrastructure.mapper.PlayerMapper;
import com.dtached.player.infrastructure.repository.PlayerRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

/**
 * Handles the free-agent market surface: discovery, visibility toggling,
 * and coach-driven releases back into the free-agent pool.
 *
 * <p>Split out of {@link PlayerService} as part of W6 (issue #681). The
 * public contract mirrors the original facade methods so every existing
 * caller is unaffected; see {@link PlayerService} for the forwarding
 * surface retained for backwards compatibility.
 */
@Service
@RequiredArgsConstructor
public class PlayerFreeAgentService {

    private final PlayerRepository playerRepository;
    private final ReleaseRecordRepository releaseRecordRepository;
    private final RosterMovementRepository rosterMovementRepository;
    private final NotificationPort notificationPort;
    private final PlayerMapper playerMapper;
    private final UserService userService;

    public List<PlayerSummaryDTO> getFreeAgents(String position, boolean includeUnverified) {
        return playerMapper.toSummaryDTOList(visibleFreeAgents(position, includeUnverified));
    }

    public List<PlayerSummaryDTO> getRecruitableFreeAgents(String position, boolean includeUnverified, Division division) {
        List<Player> eligible = visibleFreeAgents(position, includeUnverified).stream()
                .filter(player -> Boolean.TRUE.equals(player.getOpenToOffers()))
                .filter(player -> division == null || player.getPreferredDivision() == division)
                .toList();
        return playerMapper.toSummaryDTOList(eligible);
    }

    private List<Player> visibleFreeAgents(String position, boolean includeUnverified) {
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
        return agents.stream()
                .filter(p -> Boolean.TRUE.equals(p.getFreeAgentVisible()) && p.getTeam() == null)
                .collect(Collectors.toList());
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
}
