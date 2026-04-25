package com.dtached.checkin.application.service;

import com.dtached.checkin.application.exception.DuplicateCheckInException;
import com.dtached.checkin.application.service.EventCheckInService.CheckInStatsSummary;
import com.dtached.checkin.application.service.EventCheckInService.RecordCheckInCommand;
import com.dtached.checkin.domain.entity.CheckInStatus;
import com.dtached.checkin.domain.entity.EventCheckIn;
import com.dtached.checkin.infrastructure.repository.EventCheckInRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class EventCheckInServiceTest {

    @Mock EventCheckInRepository repository;
    @InjectMocks EventCheckInService service;

    @Test
    void recordCheckIn_happyPath_savesNewRow() {
        when(repository.findByEventIdAndPlayerId(1L, 10L)).thenReturn(Optional.empty());
        when(repository.save(any(EventCheckIn.class))).thenAnswer(inv -> {
            EventCheckIn e = inv.getArgument(0);
            e.setId(99L);
            return e;
        });

        EventCheckIn saved = service.recordCheckIn(new RecordCheckInCommand(
                1L, 10L, 100L, 200L, CheckInStatus.CHECKED_IN, "walked up", 7L));

        ArgumentCaptor<EventCheckIn> captor = ArgumentCaptor.forClass(EventCheckIn.class);
        verify(repository).save(captor.capture());
        EventCheckIn persisted = captor.getValue();
        assertThat(persisted.getEventId()).isEqualTo(1L);
        assertThat(persisted.getPlayerId()).isEqualTo(10L);
        assertThat(persisted.getStatus()).isEqualTo(CheckInStatus.CHECKED_IN);
        assertThat(persisted.getCheckedInByUserId()).isEqualTo(7L);
        assertThat(saved.getId()).isEqualTo(99L);
    }

    @Test
    void recordCheckIn_nullStatus_defaultsToPending() {
        when(repository.findByEventIdAndPlayerId(1L, 10L)).thenReturn(Optional.empty());
        when(repository.save(any(EventCheckIn.class))).thenAnswer(inv -> inv.getArgument(0));

        service.recordCheckIn(new RecordCheckInCommand(
                1L, 10L, 100L, 200L, null, null, null));

        ArgumentCaptor<EventCheckIn> captor = ArgumentCaptor.forClass(EventCheckIn.class);
        verify(repository).save(captor.capture());
        assertThat(captor.getValue().getStatus()).isEqualTo(CheckInStatus.PENDING);
    }

    @Test
    void recordCheckIn_duplicate_throwsAndDoesNotSave() {
        EventCheckIn existing = EventCheckIn.builder()
                .eventId(1L).playerId(10L).teamId(100L).divisionId(200L).build();
        when(repository.findByEventIdAndPlayerId(1L, 10L)).thenReturn(Optional.of(existing));

        assertThatThrownBy(() -> service.recordCheckIn(new RecordCheckInCommand(
                1L, 10L, 100L, 200L, CheckInStatus.CHECKED_IN, null, null)))
                .isInstanceOf(DuplicateCheckInException.class);

        verify(repository, never()).save(any());
    }

    @Test
    void statsFor_aggregatesAcrossAllFourStatuses() {
        when(repository.countByEventIdAndStatus(1L, CheckInStatus.CHECKED_IN)).thenReturn(12L);
        when(repository.countByEventIdAndStatus(1L, CheckInStatus.PENDING)).thenReturn(3L);
        when(repository.countByEventIdAndStatus(1L, CheckInStatus.FLAGGED)).thenReturn(2L);
        when(repository.countByEventIdAndStatus(1L, CheckInStatus.DENIED)).thenReturn(1L);

        CheckInStatsSummary summary = service.statsFor(1L);

        assertThat(summary.totalCheckedIn()).isEqualTo(12L);
        assertThat(summary.totalPending()).isEqualTo(3L);
        assertThat(summary.totalFlagged()).isEqualTo(2L);
        assertThat(summary.totalDenied()).isEqualTo(1L);
    }
}
