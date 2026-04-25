package com.dtached.checkin.application.service;

import com.dtached.checkin.application.exception.CheckInNotFoundException;
import com.dtached.checkin.application.exception.IllegalCheckInTransitionException;
import com.dtached.checkin.domain.entity.CheckInResolveReason;
import com.dtached.checkin.domain.entity.CheckInStatus;
import com.dtached.checkin.domain.entity.EventCheckIn;
import com.dtached.checkin.infrastructure.repository.EventCheckInRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Admin-facing service for the H.8 resolve queue: approving or denying
 * PENDING/FLAGGED check-ins and listing the pending work for a given event.
 *
 * <p>Each resolve call is its own transaction boundary (via the class-level
 * {@link Transactional}). Approving a row that is already CHECKED_IN is a
 * logged no-op — denial is strict and will throw on a terminal row.
 */
@Service
@Transactional
@RequiredArgsConstructor
@Slf4j
public class CheckInResolveService {

    private final EventCheckInRepository repository;

    /**
     * Approve a check-in (PENDING|FLAGGED → CHECKED_IN). Idempotent for rows
     * already in CHECKED_IN.
     *
     * @throws CheckInNotFoundException        if no live row matches the id.
     * @throws IllegalCheckInTransitionException if the row is DENIED.
     */
    public EventCheckIn approve(Long checkInId, Long adminUserId, String notesOptional) {
        EventCheckIn row = repository.findById(checkInId)
                .orElseThrow(() -> new CheckInNotFoundException(
                        "No check-in found with id " + checkInId));
        if (row.getStatus() == CheckInStatus.CHECKED_IN) {
            log.debug("approve({}) is a no-op — row is already CHECKED_IN", checkInId);
            return row;
        }
        CheckInStateTransition.verifyCanApprove(row.getStatus());

        row.setStatus(CheckInStatus.CHECKED_IN);
        row.setResolvedAt(LocalDateTime.now());
        row.setResolvedByUserId(adminUserId);
        appendNotes(row, notesOptional);
        EventCheckIn saved = repository.save(row);
        log.info("Approved check-in {} for event {} player {} by admin {}",
                saved.getId(), saved.getEventId(), saved.getPlayerId(), adminUserId);
        return saved;
    }

    /**
     * Deny a check-in (PENDING|FLAGGED → DENIED). Reason is required.
     *
     * @throws CheckInNotFoundException        if no live row matches the id.
     * @throws IllegalCheckInTransitionException if the row is CHECKED_IN or DENIED.
     */
    public EventCheckIn deny(Long checkInId,
                             Long adminUserId,
                             CheckInResolveReason reason,
                             String notesOptional) {
        Objects.requireNonNull(reason, "reason is required when denying a check-in");
        EventCheckIn row = repository.findById(checkInId)
                .orElseThrow(() -> new CheckInNotFoundException(
                        "No check-in found with id " + checkInId));
        CheckInStateTransition.verifyCanDeny(row.getStatus());

        row.setStatus(CheckInStatus.DENIED);
        row.setResolvedReason(reason);
        row.setResolvedAt(LocalDateTime.now());
        row.setResolvedByUserId(adminUserId);
        appendNotes(row, notesOptional);
        EventCheckIn saved = repository.save(row);
        log.info("Denied check-in {} for event {} player {} reason {} by admin {}",
                saved.getId(), saved.getEventId(), saved.getPlayerId(), reason, adminUserId);
        return saved;
    }

    /**
     * Apply the same action to a batch of check-ins. Each id is processed in its
     * own try/catch so a single bad id does not block the rest — this is
     * <strong>not</strong> atomic and partial success is expected. Callers
     * inspect {@link BulkResolveResult#errors()} for the list of failures.
     */
    public BulkResolveResult bulkResolve(Long eventId, BulkResolveCommand cmd) {
        Objects.requireNonNull(cmd, "cmd");
        Objects.requireNonNull(cmd.action(), "cmd.action");
        Objects.requireNonNull(cmd.checkInIds(), "cmd.checkInIds");
        if (cmd.action() == BulkAction.DENY && cmd.reasonIfDeny() == null) {
            throw new IllegalArgumentException("reason is required when bulk action is DENY");
        }
        int approved = 0;
        int denied = 0;
        List<String> errors = new ArrayList<>();
        for (Long id : cmd.checkInIds()) {
            try {
                if (cmd.action() == BulkAction.APPROVE) {
                    approve(id, cmd.adminUserId(), cmd.notesOptional());
                    approved++;
                } else {
                    deny(id, cmd.adminUserId(), cmd.reasonIfDeny(), cmd.notesOptional());
                    denied++;
                }
            } catch (CheckInNotFoundException e) {
                errors.add(id + ": NOT_FOUND");
            } catch (IllegalCheckInTransitionException e) {
                errors.add(id + ": ILLEGAL_TRANSITION");
            } catch (RuntimeException e) {
                log.warn("Unexpected failure resolving check-in {}: {}", id, e.getMessage());
                errors.add(id + ": ERROR");
            }
        }
        if (eventId != null) {
            log.info("Bulk resolve on event {} approved={} denied={} errors={}",
                    eventId, approved, denied, errors.size());
        }
        return new BulkResolveResult(approved, denied, errors);
    }

    @Transactional(readOnly = true)
    public Page<EventCheckIn> queue(Long eventId, CheckInStatus status, Pageable pageable) {
        return repository.findByEventIdAndStatus(eventId, status, pageable);
    }

    private static void appendNotes(EventCheckIn row, String notesOptional) {
        if (notesOptional == null || notesOptional.isBlank()) return;
        String existing = row.getNotes();
        row.setNotes(existing == null || existing.isBlank()
                ? notesOptional
                : existing + "\n" + notesOptional);
    }

    /** Action selector for {@link #bulkResolve(Long, BulkResolveCommand)}. */
    public enum BulkAction { APPROVE, DENY }

    /** Imperative command for {@link #bulkResolve(Long, BulkResolveCommand)}. */
    public record BulkResolveCommand(
            List<Long> checkInIds,
            BulkAction action,
            CheckInResolveReason reasonIfDeny,
            Long adminUserId,
            String notesOptional
    ) {}

    /** Aggregate outcome of a bulk resolve call. Partial success is expected. */
    public record BulkResolveResult(int approvedCount, int deniedCount, List<String> errors) {}
}
