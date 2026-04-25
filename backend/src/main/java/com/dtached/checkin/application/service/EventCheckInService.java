package com.dtached.checkin.application.service;

import com.dtached.checkin.application.exception.DuplicateCheckInException;
import com.dtached.checkin.domain.entity.CheckInStatus;
import com.dtached.checkin.domain.entity.EventCheckIn;
import com.dtached.checkin.infrastructure.repository.EventCheckInRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Write-side service for per-event check-in rows (issue #855 H.7).
 *
 * <p>The unique (event_id, player_id) constraint in {@code V98} is the
 * authoritative duplicate guard — but we still probe the table before insert
 * so we can raise a typed exception and return 409 to the operator instead of
 * leaking a raw {@link org.springframework.dao.DataIntegrityViolationException}.
 */
@Service
@Transactional
@RequiredArgsConstructor
@Slf4j
public class EventCheckInService {

    private final EventCheckInRepository repository;

    /**
     * Record a new check-in. Throws {@link DuplicateCheckInException} (HTTP 409)
     * if the player already has a row for this event.
     */
    public EventCheckIn recordCheckIn(RecordCheckInCommand cmd) {
        repository.findByEventIdAndPlayerId(cmd.eventId(), cmd.playerId())
                .ifPresent(existing -> {
                    throw new DuplicateCheckInException(
                            "Check-in already exists for event " + cmd.eventId()
                                    + " and player " + cmd.playerId());
                });

        CheckInStatus status = cmd.status() != null ? cmd.status() : CheckInStatus.PENDING;
        EventCheckIn row = EventCheckIn.builder()
                .eventId(cmd.eventId())
                .playerId(cmd.playerId())
                .teamId(cmd.teamId())
                .divisionId(cmd.divisionId())
                .status(status)
                .notes(cmd.notes())
                .checkedInByUserId(cmd.checkedInByUserId())
                .build();
        EventCheckIn saved = repository.save(row);
        log.info("Recorded check-in {} for event {} player {} status {}",
                saved.getId(), saved.getEventId(), saved.getPlayerId(), saved.getStatus());
        return saved;
    }

    @Transactional(readOnly = true)
    public Page<EventCheckIn> listByStatus(Long eventId, CheckInStatus status, Pageable pageable) {
        if (status == null) {
            return repository.findByEventId(eventId, pageable);
        }
        return repository.findByEventIdAndStatus(eventId, status, pageable);
    }

    @Transactional(readOnly = true)
    public CheckInStatsSummary statsFor(Long eventId) {
        long checkedIn = repository.countByEventIdAndStatus(eventId, CheckInStatus.CHECKED_IN);
        long pending = repository.countByEventIdAndStatus(eventId, CheckInStatus.PENDING);
        long flagged = repository.countByEventIdAndStatus(eventId, CheckInStatus.FLAGGED);
        long denied = repository.countByEventIdAndStatus(eventId, CheckInStatus.DENIED);
        return new CheckInStatsSummary(checkedIn, pending, flagged, denied);
    }

    /** Imperative command for {@link #recordCheckIn(RecordCheckInCommand)}. */
    public record RecordCheckInCommand(
            Long eventId,
            Long playerId,
            Long teamId,
            Long divisionId,
            CheckInStatus status,
            String notes,
            Long checkedInByUserId
    ) {}

    /** Aggregate counts for a single event (used by the stats endpoint). */
    public record CheckInStatsSummary(
            long totalCheckedIn,
            long totalPending,
            long totalFlagged,
            long totalDenied
    ) {}
}
