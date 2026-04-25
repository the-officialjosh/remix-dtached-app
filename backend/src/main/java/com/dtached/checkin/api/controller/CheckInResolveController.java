package com.dtached.checkin.api.controller;

import com.dtached.auth.application.service.UserService;
import com.dtached.auth.domain.entity.User;
import com.dtached.checkin.api.request.ApproveCheckInRequest;
import com.dtached.checkin.api.request.BulkResolveRequest;
import com.dtached.checkin.api.request.DenyCheckInRequest;
import com.dtached.checkin.api.response.BulkResolveResponse;
import com.dtached.checkin.api.response.CheckInQueueItem;
import com.dtached.checkin.api.response.CheckInQueueResponse;
import com.dtached.checkin.api.response.CheckInResolveResponse;
import com.dtached.checkin.application.exception.CheckInNotFoundException;
import com.dtached.checkin.application.exception.IllegalCheckInTransitionException;
import com.dtached.checkin.application.service.CheckInResolveService;
import com.dtached.checkin.application.service.CheckInResolveService.BulkResolveCommand;
import com.dtached.checkin.application.service.CheckInResolveService.BulkResolveResult;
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
 * Admin resolve queue for flagged / pending check-ins (issue #866 H.8).
 *
 * <ul>
 *   <li>{@code GET  /queue} — paged list filtered by status (defaults to FLAGGED).</li>
 *   <li>{@code POST /{checkInId}/approve} — PENDING|FLAGGED → CHECKED_IN.</li>
 *   <li>{@code POST /{checkInId}/deny}    — PENDING|FLAGGED → DENIED (reason required).</li>
 *   <li>{@code POST /queue/bulk-resolve}  — same actions applied to a batch.</li>
 * </ul>
 *
 * <p>Authorization: ADMIN role always passes; non-admins must hold a live
 * {@code ADMIN}-scope {@code UserEventScope} grant on the event.
 */
@RestController
@RequestMapping("/api/events/{eventId}/check-in")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN') or @staffPermissionEvaluator.hasEventScope(#eventId, 'ADMIN', authentication)")
@Slf4j
public class CheckInResolveController {

    private final CheckInResolveService service;
    private final UserService userService;

    @GetMapping("/queue")
    public ResponseEntity<CheckInQueueResponse> queue(
            @PathVariable Long eventId,
            @RequestParam(defaultValue = "FLAGGED") CheckInStatus status,
            Pageable pageable
    ) {
        Page<EventCheckIn> page = service.queue(eventId, status, pageable);
        List<CheckInQueueItem> items = page.getContent().stream().map(this::toQueueItem).toList();
        return ResponseEntity.ok(new CheckInQueueResponse(
                items,
                page.getTotalElements(),
                page.getNumber(),
                page.getSize()
        ));
    }

    @PostMapping("/{checkInId}/approve")
    public ResponseEntity<CheckInResolveResponse> approve(
            @PathVariable Long eventId,
            @PathVariable Long checkInId,
            @Valid @RequestBody ApproveCheckInRequest body,
            Authentication authentication
    ) {
        Long adminId = resolveActorId(authentication);
        EventCheckIn saved = service.approve(checkInId, adminId, body.notes());
        return ResponseEntity.ok(toResolveResponse(saved));
    }

    @PostMapping("/{checkInId}/deny")
    public ResponseEntity<CheckInResolveResponse> deny(
            @PathVariable Long eventId,
            @PathVariable Long checkInId,
            @Valid @RequestBody DenyCheckInRequest body,
            Authentication authentication
    ) {
        Long adminId = resolveActorId(authentication);
        EventCheckIn saved = service.deny(checkInId, adminId, body.reason(), body.notes());
        return ResponseEntity.ok(toResolveResponse(saved));
    }

    @PostMapping("/queue/bulk-resolve")
    public ResponseEntity<BulkResolveResponse> bulkResolve(
            @PathVariable Long eventId,
            @Valid @RequestBody BulkResolveRequest body,
            Authentication authentication
    ) {
        Long adminId = resolveActorId(authentication);
        BulkResolveCommand cmd = new BulkResolveCommand(
                body.checkInIds(),
                body.action(),
                body.reason(),
                adminId,
                body.notes()
        );
        BulkResolveResult result = service.bulkResolve(eventId, cmd);
        return ResponseEntity.ok(new BulkResolveResponse(
                result.approvedCount(),
                result.deniedCount(),
                result.errors()
        ));
    }

    @ExceptionHandler(CheckInNotFoundException.class)
    public ResponseEntity<Map<String, Object>> handleNotFound(CheckInNotFoundException ex) {
        return ResponseEntity.status(404).body(Map.of(
                "error", "CHECK_IN_NOT_FOUND",
                "message", ex.getMessage()
        ));
    }

    @ExceptionHandler(IllegalCheckInTransitionException.class)
    public ResponseEntity<Map<String, Object>> handleIllegalTransition(IllegalCheckInTransitionException ex) {
        return ResponseEntity.status(409).body(Map.of(
                "error", "ILLEGAL_TRANSITION",
                "message", ex.getMessage()
        ));
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<Map<String, Object>> handleIllegalArg(IllegalArgumentException ex) {
        return ResponseEntity.badRequest().body(Map.of(
                "error", "INVALID_REQUEST",
                "message", ex.getMessage()
        ));
    }

    private CheckInQueueItem toQueueItem(EventCheckIn e) {
        return new CheckInQueueItem(
                e.getId(),
                e.getPlayerId(),
                e.getTeamId(),
                e.getDivisionId(),
                e.getStatus(),
                e.getResolvedReason(),
                e.getResolvedAt(),
                e.getResolvedByUserId(),
                e.getCreatedAt()
        );
    }

    private CheckInResolveResponse toResolveResponse(EventCheckIn e) {
        return new CheckInResolveResponse(
                e.getId(),
                e.getPlayerId(),
                e.getTeamId(),
                e.getDivisionId(),
                e.getStatus(),
                e.getResolvedReason(),
                e.getResolvedAt(),
                e.getResolvedByUserId(),
                e.getCreatedAt(),
                e.getUpdatedAt()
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
