package com.dtached.team.application.service;

import com.dtached.team.api.response.ScoringPlayerDTO;
import com.dtached.audit.api.response.ActivityFeedItemDTO;
import com.dtached.media.api.response.MediaDTO;
import com.dtached.admin.api.response.StaffCoachAppDTO;
import com.dtached.admin.api.response.StaffDashboardDTO;
import com.dtached.admin.api.response.StaffEventScopeDTO;
import com.dtached.admin.api.response.StaffGameDTO;
import com.dtached.admin.api.response.StaffPlayerDTO;
import com.dtached.admin.api.response.StaffTeamDTO;
import com.dtached.auth.domain.entity.UserEventScope;
import com.dtached.auth.infrastructure.repository.UserEventScopeRepository;
import com.dtached.shared.domain.enums.UserEventScopeType;
import com.dtached.team.infrastructure.mapper.StaffMapper;
import com.dtached.player.domain.entity.Player;
import com.dtached.team.domain.entity.Team;
import com.dtached.event.domain.entity.TournamentEvent;
import com.dtached.auth.domain.entity.User;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import com.dtached.auth.application.service.UserService;
import com.dtached.team.application.service.TeamService;
import com.dtached.coach.application.service.CoachApplicationService;
import com.dtached.event.application.service.EventService;
import com.dtached.event.application.service.GameService;
import com.dtached.media.application.service.MediaService;
import com.dtached.player.application.service.PlayerService;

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
    private final UserEventScopeRepository userEventScopeRepository;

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

    @Transactional(readOnly = true)
    public List<ScoringPlayerDTO> scoringRoster(Long teamId) {
        return teamService.findById(teamId).getPlayers().stream()
                .filter(p -> "ON_TEAM".equals(p.getStatus()))
                .map(staffMapper::toScoringPlayerDTO)
                .toList();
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

    /**
     * Active {@link UserEventScopeType} grants the authenticated staff user
     * holds on a single event. ADMIN users implicitly have every scope —
     * callers should short-circuit on role before invoking this.
     */
    @Transactional(readOnly = true)
    public List<UserEventScopeType> getMyEventScopes(String email, Long eventId) {
        User user = userService.findByEmail(email);
        return userEventScopeRepository
                .findByUserIdAndEventIdAndRevokedAtIsNull(user.getId(), eventId)
                .stream()
                .map(UserEventScope::getScope)
                .distinct()
                .toList();
    }

    /**
     * All active scope grants the authenticated staff user holds, grouped by
     * event. Used by the staff dashboard to render a "My event permissions"
     * panel without a second round-trip per event.
     */
    @Transactional(readOnly = true)
    public List<StaffEventScopeDTO> getAllMyEventScopes(String email) {
        User user = userService.findByEmail(email);
        List<UserEventScope> grants = userEventScopeRepository
                .findByUserIdAndRevokedAtIsNull(user.getId());

        Map<Long, StaffEventScopeDTO> byEvent = new LinkedHashMap<>();
        for (UserEventScope grant : grants) {
            TournamentEvent event = grant.getEvent();
            if (event == null) continue;
            StaffEventScopeDTO dto = byEvent.computeIfAbsent(event.getId(), id ->
                    StaffEventScopeDTO.builder()
                            .eventId(id)
                            .eventName(event.getName())
                            .scopes(new ArrayList<>())
                            .build());
            if (!dto.getScopes().contains(grant.getScope())) {
                dto.getScopes().add(grant.getScope());
            }
        }
        return new ArrayList<>(byEvent.values())
                .stream()
                .sorted(Comparator.comparing(StaffEventScopeDTO::getEventName,
                        Comparator.nullsLast(String::compareToIgnoreCase)))
                .toList();
    }
}
