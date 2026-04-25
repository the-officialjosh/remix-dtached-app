package com.dtached.checkin.application.service;

import com.dtached.checkin.application.exception.CheckInNotFoundException;
import com.dtached.checkin.application.exception.IllegalCheckInTransitionException;
import com.dtached.checkin.application.service.CheckInResolveService.BulkAction;
import com.dtached.checkin.application.service.CheckInResolveService.BulkResolveCommand;
import com.dtached.checkin.application.service.CheckInResolveService.BulkResolveResult;
import com.dtached.checkin.domain.entity.CheckInResolveReason;
import com.dtached.checkin.domain.entity.CheckInStatus;
import com.dtached.checkin.domain.entity.EventCheckIn;
import com.dtached.checkin.infrastructure.repository.EventCheckInRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Service-level behaviour for the resolve queue (issue #866 H.8): transition
 * guards, idempotent approve, bulk partial-success accounting.
 */
@ExtendWith(MockitoExtension.class)
class CheckInResolveServiceTest {

    @Mock EventCheckInRepository repository;
    @InjectMocks CheckInResolveService service;

    private EventCheckIn row(Long id, CheckInStatus status) {
        EventCheckIn e = EventCheckIn.builder()
                .eventId(1L).playerId(10L).teamId(100L).divisionId(200L)
                .status(status)
                .build();
        e.setId(id);
        return e;
    }

    private void stubSavePassthrough() {
        when(repository.save(any(EventCheckIn.class))).thenAnswer(inv -> inv.getArgument(0));
    }

    @Test
    void approve_pendingRow_transitionsToCheckedIn() {
        EventCheckIn pending = row(1L, CheckInStatus.PENDING);
        when(repository.findById(1L)).thenReturn(Optional.of(pending));
        stubSavePassthrough();

        EventCheckIn result = service.approve(1L, 77L, "cleared");

        assertThat(result.getStatus()).isEqualTo(CheckInStatus.CHECKED_IN);
        assertThat(result.getResolvedByUserId()).isEqualTo(77L);
        assertThat(result.getResolvedAt()).isNotNull();
        assertThat(result.getNotes()).isEqualTo("cleared");
        verify(repository).save(pending);
    }

    @Test
    void approve_checkedInRow_isIdempotentNoOp() {
        EventCheckIn done = row(1L, CheckInStatus.CHECKED_IN);
        when(repository.findById(1L)).thenReturn(Optional.of(done));

        EventCheckIn result = service.approve(1L, 77L, null);

        assertThat(result.getStatus()).isEqualTo(CheckInStatus.CHECKED_IN);
        verify(repository, never()).save(any(EventCheckIn.class));
    }

    @Test
    void approve_deniedRow_throws() {
        EventCheckIn denied = row(1L, CheckInStatus.DENIED);
        when(repository.findById(1L)).thenReturn(Optional.of(denied));

        assertThatThrownBy(() -> service.approve(1L, 77L, null))
                .isInstanceOf(IllegalCheckInTransitionException.class);
    }

    @Test
    void approve_missingRow_throwsNotFound() {
        when(repository.findById(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.approve(999L, 1L, null))
                .isInstanceOf(CheckInNotFoundException.class);
    }

    @Test
    void deny_pendingRow_transitionsWithReason() {
        EventCheckIn pending = row(2L, CheckInStatus.PENDING);
        when(repository.findById(2L)).thenReturn(Optional.of(pending));
        stubSavePassthrough();

        EventCheckIn result = service.deny(2L, 77L, CheckInResolveReason.CARD_REQUIRED, "no card");

        assertThat(result.getStatus()).isEqualTo(CheckInStatus.DENIED);
        assertThat(result.getResolvedReason()).isEqualTo(CheckInResolveReason.CARD_REQUIRED);
        assertThat(result.getResolvedByUserId()).isEqualTo(77L);
        assertThat(result.getNotes()).isEqualTo("no card");
    }

    @Test
    void deny_withoutReason_throwsNpe() {
        // We never reach the repository when reason is null — guard fires first.
        assertThatThrownBy(() -> service.deny(1L, 77L, null, null))
                .isInstanceOf(NullPointerException.class);
    }

    @Test
    void deny_alreadyCheckedInRow_throwsIllegalTransition() {
        EventCheckIn done = row(3L, CheckInStatus.CHECKED_IN);
        when(repository.findById(3L)).thenReturn(Optional.of(done));

        assertThatThrownBy(() -> service.deny(3L, 77L, CheckInResolveReason.ADMIN_OVERRIDE, null))
                .isInstanceOf(IllegalCheckInTransitionException.class);
    }

    @Test
    void bulkResolve_mixedIds_reportsCountsAndErrors() {
        EventCheckIn ok = row(1L, CheckInStatus.FLAGGED);
        EventCheckIn terminal = row(2L, CheckInStatus.DENIED);
        when(repository.findById(1L)).thenReturn(Optional.of(ok));
        when(repository.findById(2L)).thenReturn(Optional.of(terminal));
        when(repository.findById(3L)).thenReturn(Optional.empty());
        stubSavePassthrough();

        BulkResolveCommand cmd = new BulkResolveCommand(
                List.of(1L, 2L, 3L), BulkAction.APPROVE, null, 77L, null
        );
        BulkResolveResult result = service.bulkResolve(1L, cmd);

        assertThat(result.approvedCount()).isEqualTo(1);
        assertThat(result.deniedCount()).isZero();
        assertThat(result.errors())
                .containsExactlyInAnyOrder("2: ILLEGAL_TRANSITION", "3: NOT_FOUND");
    }

    @Test
    void bulkResolve_denyAction_requiresReason() {
        BulkResolveCommand cmd = new BulkResolveCommand(
                List.of(1L), BulkAction.DENY, null, 77L, null
        );
        assertThatThrownBy(() -> service.bulkResolve(1L, cmd))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
