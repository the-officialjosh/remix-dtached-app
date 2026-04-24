package com.dtached.checkin.api.controller;

import com.dtached.auth.application.service.UserService;
import com.dtached.auth.domain.entity.User;
import com.dtached.checkin.api.request.CheckInRequest;
import com.dtached.checkin.api.response.CheckInListResponse;
import com.dtached.checkin.api.response.CheckInResponse;
import com.dtached.checkin.api.response.CheckInStatsResponse;
import com.dtached.checkin.application.exception.DuplicateCheckInException;
import com.dtached.checkin.application.service.EventCheckInService;
import com.dtached.checkin.application.service.EventCheckInService.CheckInStatsSummary;
import com.dtached.checkin.application.service.EventCheckInService.RecordCheckInCommand;
import com.dtached.checkin.domain.entity.CheckInStatus;
import com.dtached.checkin.domain.entity.EventCheckIn;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * Event-scoped check-in endpoints (issue #855 H.7).
 *
 * <ul>
 *   <li>{@code POST /api/events/{eventId}/check-in} — record a decision.</li>
 *   <li>{@code GET  /api/events/{eventId}/check-ins} — paged list, optional status filter.</li>
 *   <li>{@code GET  /api/events/{eventId}/check-in/stats} — aggregate counts for the dashboard.</li>
 * </ul>
 *
 * <p>Authorization: ADMIN role always passes. Non-admins must hold a live
 * {@code CHECKIN} {@link com.dtached.shared.domain.enums.UserEventScopeType}
 * grant on the event.
 */
@RestController
@RequestMapping("/api/events/{eventId}")
@RequiredArgsConstructor
@Slf4j
public class EventCheckInController {

    private final EventCheckInService service;
    private final UserService userService;

    @PostMapping("/check-in")
    @PreAuthorize("hasRole('ADMIN') or @staffPermissionEvaluator.hasEventScope(#eventId, 'CHECKIN', authentication)")
    public ResponseEntity<CheckInResponse> record(@PathVariable Long eventId,
                                                   @Valid @RequestBody CheckInRequest body,
                                                   Authentication authentication) {
        Long actorId = resolveActorId(authentication);
        RecordCheckInCommand cmd = new RecordCheckInCommand(
                eventId,
                body.getPlayerId(),
                body.getTeamId(),
                body.getDivisionId(),
                body.getStatus(),
                body.getNotes(),
                actorId
        );
        EventCheckIn saved = service.recordCheckIn(cmd);
        return ResponseEntity.ok(toResponse(saved));
    }

    @GetMapping("/check-ins")
    @PreAuthorize("hasRole('ADMIN') or @staffPermissionEvaluator.hasEventScope(#eventId, 'CHECKIN', authentication)")
    public ResponseEntity<CheckInListResponse> list(@PathVariable Long eventId,
                                                     @RequestParam(required = false) CheckInStatus status,
                                                     Pageable pageable) {
        Page<EventCheckIn> page = service.listByStatus(eventId, status, pageable);
        List<CheckInResponse> rows = page.getContent().stream().map(this::toResponse).toList();
        return ResponseEntity.ok(new CheckInListResponse(
                rows,
                page.getTotalElements(),
                page.getNumber(),
                page.getSize()
        ));
    }

    @GetMapping("/check-in/stats")
    @PreAuthorize("hasRole('ADMIN') or @staffPermissionEvaluator.hasEventScope(#eventId, 'CHECKIN', authentication)")
    public ResponseEntity<CheckInStatsResponse> stats(@PathVariable Long eventId) {
        CheckInStatsSummary summary = service.statsFor(eventId);
        long total = summary.totalCheckedIn()
                + summary.totalPending()
                + summary.totalFlagged()
                + summary.totalDenied();
        double pct = summary.totalCheckedIn() * 100.0 / Math.max(total, 1L);
        return ResponseEntity.ok(new CheckInStatsResponse(
                summary.totalCheckedIn(),
                summary.totalPending(),
                summary.totalFlagged(),
                summary.totalDenied(),
                total,
                pct
        ));
    }

    @ExceptionHandler(DuplicateCheckInException.class)
    public ResponseEntity<Map<String, Object>> handleDuplicate(DuplicateCheckInException ex) {
        return ResponseEntity.status(409).body(Map.of(
                "error", "DUPLICATE_CHECK_IN",
                "message", ex.getMessage()
        ));
    }

    private CheckInResponse toResponse(EventCheckIn e) {
        return new CheckInResponse(
                e.getId(),
                e.getEventId(),
                e.getPlayerId(),
                e.getTeamId(),
                e.getDivisionId(),
                e.getStatus(),
                e.getCheckedInByUserId(),
                e.getCreatedAt()
        );
    }

    private Long resolveActorId(Authentication authentication) {
        if (authentication == null || authentication.getName() == null) return null;
        try {
            User user = userService.findByEmail(authentication.getName());
            return user != null ? user.getId() : null;
        } catch (RuntimeException e) {
            log.debug("Could not resolve actor id from authentication: {}", e.getMessage());
            return null;
        }
    }
}
