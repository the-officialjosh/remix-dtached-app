package com.dtached.service;

import com.dtached.dto.ActivityFeedItemDTO;
import com.dtached.dto.MediaDTO;
import com.dtached.dto.StaffCoachAppDTO;
import com.dtached.dto.StaffDashboardDTO;
import com.dtached.dto.StaffGameDTO;
import com.dtached.dto.StaffPlayerDTO;
import com.dtached.dto.StaffTeamDTO;
import com.dtached.mapper.StaffMapper;
import com.dtached.model.Player;
import com.dtached.model.Team;
import com.dtached.model.TournamentEvent;
import com.dtached.model.User;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;

/**
 * Orchestrator for the /api/staff endpoints.
 *
 * <p>Holds zero repositories: every read/write is delegated to the owning
 * domain service ({@link PlayerService}, {@link TeamService},
 * {@link GameService}, {@link MediaService}, {@link EventService},
 * {@link CoachApplicationService}, {@link UserService}). StaffService's job
 * is limited to (1) assembling the staff-dashboard aggregation, (2) mapping
 * domain entities to the staff-facing DTO shapes via {@link StaffMapper},
 * and (3) wiring up the multi-entity media upload flow.
 *
 * <p>Previous version injected 7 repositories across 6 domains — see
 * issue #530 for the motivation. Same REST response shapes are preserved.
 */
@Service
@RequiredArgsConstructor
public class StaffService {

    private final PlayerService playerService;
    private final TeamService teamService;
    private final GameService gameService;
    private final MediaService mediaService;
    private final EventService eventService;
    private final CoachApplicationService coachApplicationService;
    private final UserService userService;
    private final StaffMapper staffMapper;

    /**
     * Update livestream URL and live scores for a game.
     * Delegates to {@link GameService#updateLivestream(Long, Map)}.
     */
    public void updateLivestream(Long gameId, Map<String, Object> data) {
        gameService.updateLivestream(gameId, data);
    }

    /**
     * Upload media (photo/video URL) linked to player and/or team.
     * Resolves each optional association through the owning domain service
     * before delegating persistence to {@link MediaService}.
     */
    public MediaDTO uploadMedia(String email, Map<String, Object> data) {
        User user = userService.findByEmail(email);
        Player player = data.containsKey("playerId")
                ? playerService.findById(Long.valueOf(data.get("playerId").toString()))
                : null;
        Team team = data.containsKey("teamId")
                ? teamService.findById(Long.valueOf(data.get("teamId").toString()))
                : null;
        TournamentEvent event = data.containsKey("eventId")
                ? eventService.findById(Long.valueOf(data.get("eventId").toString()))
                : null;
        return mediaService.createFromUrl(user, player, team, event, data);
    }

    /** Aggregate counts for the staff dashboard. */
    public StaffDashboardDTO getDashboard() {
        return StaffDashboardDTO.builder()
                .totalUsers(userService.countAll())
                .totalTeams(teamService.countAll())
                .totalPlayers(playerService.countAll())
                .totalGames(gameService.countAll())
                .unverifiedPlayers(playerService.countUnverified())
                .build();
    }

    /** Read-only player list mapped to staff DTOs. */
    public List<StaffPlayerDTO> getPlayers() {
        return staffMapper.toStaffPlayerDTOList(playerService.findAll());
    }

    /** Read-only team list mapped to staff DTOs. */
    public List<StaffTeamDTO> getTeams() {
        return staffMapper.toStaffTeamDTOList(teamService.findAll());
    }

    /** Read-only game list mapped to staff DTOs. */
    public List<StaffGameDTO> getGames() {
        return staffMapper.toStaffGameDTOList(gameService.findAll());
    }

    /** Verify a player by ID — sets isVerified to true. */
    public void verifyPlayer(Long playerId) {
        playerService.verifyPlayerById(playerId);
    }

    /** All coach applications mapped to staff DTOs. */
    public List<StaffCoachAppDTO> getCoachApplications() {
        return staffMapper.toStaffCoachAppDTOList(coachApplicationService.getAllApplications());
    }

    /** Latest 10 user registrations mapped to the unified activity-feed DTO. */
    public List<ActivityFeedItemDTO> getRecentActivity() {
        return staffMapper.toRecentUserActivityDTOList(userService.findRecentRegistrations());
    }
}
