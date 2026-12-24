package com.dtached.team.api.controller;


import com.dtached.team.api.response.ScoringPlayerDTO;
import com.dtached.audit.api.response.ActivityFeedItemDTO;
import com.dtached.admin.api.response.StaffDashboardDTO;
import com.dtached.admin.api.response.StaffEventScopeDTO;
import com.dtached.admin.api.response.StaffPlayerDTO;
import com.dtached.admin.api.response.StaffTeamDTO;
import com.dtached.admin.api.response.StaffGameDTO;
import com.dtached.admin.api.response.StaffCoachAppDTO;
import com.dtached.shared.domain.enums.UserEventScopeType;
import com.dtached.auth.application.service.UserService;
import com.dtached.event.api.request.StaffGameClockRequest;
import com.dtached.event.api.request.StaffGameScoreRequest;
import com.dtached.event.api.response.PublicGameResponse;
import com.dtached.event.application.service.GameClockService;
import com.dtached.event.application.service.GameScoreService;
import com.dtached.media.api.response.MediaDTO;
import com.dtached.team.api.request.UpdateLivestreamRequest;
import com.dtached.team.api.request.UploadMediaRequest;
import com.dtached.team.application.service.StaffService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import com.dtached.player.domain.entity.Player;

@RestController
@RequestMapping("/api/staff")
@PreAuthorize("@staffPermissionEvaluator.isStaffOrAdmin(authentication)")
@RequiredArgsConstructor
public class StaffController {

    private final StaffService staffService;
    private final GameScoreService gameScoreService;
    private final GameClockService gameClockService;
    private final UserService userService;

    // ─── Existing Endpoints ───

    /**
     * Apply a live score update from the staff portal (plan C.2 / #739).
     * Pass {@code Idempotency-Key} header to make retries safe; see
     * {@link GameScoreService} for the replay/conflict contract.
     */
    @PostMapping("/games/{id}/score")
    @PreAuthorize("@staffPermissionEvaluator.canScoreGame(#id, authentication)")
    public ResponseEntity<PublicGameResponse> applyScore(
            @PathVariable Long id,
            @Valid @RequestBody StaffGameScoreRequest request,
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey,
            Authentication authentication
    ) {
        Long userId = userService.findByEmail(authentication.getName()).getId();
        return ResponseEntity.ok(gameScoreService.applyScore(id, request, userId, idempotencyKey));
    }

    /**
     * Mutate the live game clock (plan C.4 / #749). Action verbs:
     * {@code START}, {@code PAUSE}, {@code RESET}, {@code SET}. Server is
     * authoritative — clients send the verb, not the derived state. See
     * {@link GameClockService} for per-action semantics.
     */
    @PatchMapping("/games/{id}/clock")
    @PreAuthorize("@staffPermissionEvaluator.canScoreGame(#id, authentication)")
    public ResponseEntity<PublicGameResponse> updateClock(
            @PathVariable Long id,
            @Valid @RequestBody StaffGameClockRequest request,
            Authentication authentication
    ) {
        Long userId = userService.findByEmail(authentication.getName()).getId();
        return ResponseEntity.ok(gameClockService.updateClock(id, request, userId));
    }

    @PutMapping("/games/{id}/livestream")
    public ResponseEntity<Map<String, String>> updateLivestream(
            @PathVariable Long id,
            @Valid @RequestBody UpdateLivestreamRequest data
    ) {
        staffService.updateLivestream(id, data.toMap());
        return ResponseEntity.ok(Map.of("message", "Livestream updated"));
    }

    @PostMapping("/media")
    public ResponseEntity<MediaDTO> uploadMedia(
            Authentication auth,
            @Valid @RequestBody UploadMediaRequest data
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(staffService.uploadMedia(auth.getName(), data.toMap()));
    }

    // ─── Staff Dashboard Read-Only Endpoints ───

    /** Overview stats for the staff dashboard. */
    @GetMapping("/dashboard")
    public ResponseEntity<StaffDashboardDTO> getDashboard() {
        return ResponseEntity.ok(staffService.getDashboard());
    }

    /** Read-only player list. */
    @GetMapping("/players")
    public ResponseEntity<List<StaffPlayerDTO>> getPlayers() {
        return ResponseEntity.ok(staffService.getPlayers());
    }

    @GetMapping("/teams/{teamId}/players")
    public ResponseEntity<List<ScoringPlayerDTO>> scoringRoster(@PathVariable Long teamId) {
        return ResponseEntity.ok(staffService.scoringRoster(teamId));
    }

    /** Read-only team list. */
    @GetMapping("/teams")
    public ResponseEntity<List<StaffTeamDTO>> getTeams() {
        return ResponseEntity.ok(staffService.getTeams());
    }

    /** Read-only game list. */
    @GetMapping("/games")
    public ResponseEntity<List<StaffGameDTO>> getGames() {
        return ResponseEntity.ok(staffService.getGames());
    }

    // ─── Staff Actions (limited write access) ───

    /** Verify a player — staff can confirm player identity. */
    @PutMapping("/players/{id}/verify")
    public ResponseEntity<?> verifyPlayer(@PathVariable Long id) {
        staffService.verifyPlayer(id);
        return ResponseEntity.ok(Map.of("message", "Player verified"));
    }

    /** View pending coach applications (read-only). */
    @GetMapping("/coach-applications")
    public ResponseEntity<List<StaffCoachAppDTO>> getCoachApplications() {
        return ResponseEntity.ok(staffService.getCoachApplications());
    }

    /** Recent user registrations (latest 10). */
    @GetMapping("/recent-activity")
    public ResponseEntity<List<ActivityFeedItemDTO>> getRecentActivity() {
        return ResponseEntity.ok(staffService.getRecentActivity());
    }

    // ─── Per-event scope introspection (V84 / issue #884) ───

    /**
     * Active {@link UserEventScopeType} grants the caller holds on a single
     * event. Lets the staff dashboard conditionally render scoring/check-in/
     * media controls without a second API call per card.
     */
    @GetMapping("/events/{eventId}/scopes")
    public ResponseEntity<List<UserEventScopeType>> getMyEventScopes(
            @PathVariable Long eventId,
            Authentication authentication) {
        return ResponseEntity.ok(staffService.getMyEventScopes(authentication.getName(), eventId));
    }

    /**
     * All active scope grants for the caller, grouped by event. Feeds the
     * dashboard "My event permissions" panel.
     */
    @GetMapping("/my-scopes")
    public ResponseEntity<List<StaffEventScopeDTO>> getAllMyEventScopes(Authentication authentication) {
        return ResponseEntity.ok(staffService.getAllMyEventScopes(authentication.getName()));
    }
}
