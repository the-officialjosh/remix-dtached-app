package com.dtached.event.application.service;

import com.dtached.event.application.service.ScheduleConflictService.ScheduleConflict;
import com.dtached.event.domain.entity.Field;
import com.dtached.event.domain.entity.Game;
import com.dtached.event.domain.entity.TournamentEvent;
import com.dtached.event.infrastructure.repository.GameRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ScheduleConflictServiceTest {

    @Mock private GameRepository gameRepository;
    @InjectMocks private ScheduleConflictService service;

    private final Long EVENT_ID = 100L;
    private final Long FIELD_A = 1L;
    private final Long FIELD_B = 2L;

    @BeforeEach
    void noop() { }

    @Test
    void findConflictsForEvent_overlappingSameField_detected() {
        LocalDateTime t = LocalDateTime.of(2026, 5, 1, 10, 0);
        Game a = makeGame(1L, FIELD_A, t, "SCHEDULED");
        Game b = makeGame(2L, FIELD_A, t.plusMinutes(30), "SCHEDULED"); // starts 30 min into a (60 min slot)

        when(gameRepository.findNonTerminalByEvent(EVENT_ID)).thenReturn(List.of(a, b));

        List<ScheduleConflict> conflicts = service.findConflictsForEvent(EVENT_ID);

        assertThat(conflicts).hasSize(1);
        ScheduleConflict c = conflicts.get(0);
        assertThat(c.gameAId()).isEqualTo(1L);
        assertThat(c.gameBId()).isEqualTo(2L);
        assertThat(c.fieldId()).isEqualTo(FIELD_A);
    }

    @Test
    void findConflictsForEvent_backToBack_noConflict() {
        LocalDateTime t = LocalDateTime.of(2026, 5, 1, 10, 0);
        Game a = makeGame(1L, FIELD_A, t, "SCHEDULED");
        Game b = makeGame(2L, FIELD_A, t.plusMinutes(60), "SCHEDULED"); // starts exactly when a ends

        when(gameRepository.findNonTerminalByEvent(EVENT_ID)).thenReturn(List.of(a, b));

        assertThat(service.findConflictsForEvent(EVENT_ID)).isEmpty();
    }

    @Test
    void findConflictsForEvent_oneTerminal_filteredByRepoQuery_noConflict() {
        // The repository query excludes terminal statuses; simulate that by only
        // returning the active game.
        LocalDateTime t = LocalDateTime.of(2026, 5, 1, 10, 0);
        Game activeGame = makeGame(2L, FIELD_A, t.plusMinutes(30), "SCHEDULED");

        when(gameRepository.findNonTerminalByEvent(EVENT_ID)).thenReturn(List.of(activeGame));

        assertThat(service.findConflictsForEvent(EVENT_ID)).isEmpty();
    }

    @Test
    void findConflictsForEvent_differentFields_noConflict() {
        LocalDateTime t = LocalDateTime.of(2026, 5, 1, 10, 0);
        Game a = makeGame(1L, FIELD_A, t, "SCHEDULED");
        Game b = makeGame(2L, FIELD_B, t.plusMinutes(30), "SCHEDULED");

        when(gameRepository.findNonTerminalByEvent(EVENT_ID)).thenReturn(List.of(a, b));

        assertThat(service.findConflictsForEvent(EVENT_ID)).isEmpty();
    }

    @Test
    void findConflictsForCandidate_excludesGameId() {
        LocalDateTime t = LocalDateTime.of(2026, 5, 1, 10, 0);
        // Repo stub will only return games matching exclude-semantics; we verify
        // the candidate overlap detection given the filtered list.
        Game existing = makeGame(99L, FIELD_A, t, "SCHEDULED");
        when(gameRepository.findNonTerminalByEventAndField(EVENT_ID, FIELD_A, 42L))
                .thenReturn(List.of(existing));

        List<ScheduleConflict> conflicts = service.findConflictsForCandidate(
                EVENT_ID, FIELD_A, t.plusMinutes(15), 60, 42L);

        assertThat(conflicts).hasSize(1);
        assertThat(conflicts.get(0).gameAId()).isEqualTo(-1L);
        assertThat(conflicts.get(0).gameBId()).isEqualTo(99L);
    }

    @Test
    void findConflictsForCandidate_noOverlap_empty() {
        LocalDateTime t = LocalDateTime.of(2026, 5, 1, 10, 0);
        Game existing = makeGame(99L, FIELD_A, t, "SCHEDULED");
        when(gameRepository.findNonTerminalByEventAndField(EVENT_ID, FIELD_A, null))
                .thenReturn(List.of(existing));

        List<ScheduleConflict> conflicts = service.findConflictsForCandidate(
                EVENT_ID, FIELD_A, t.plusMinutes(60), 60, null); // back-to-back

        assertThat(conflicts).isEmpty();
    }

    // ─── helpers ───────────────────────────────────────────────────────
    private static Game makeGame(Long id, Long fieldId, LocalDateTime start, String status) {
        Game g = new Game();
        setId(g, id);
        Field f = new Field();
        setId(f, fieldId);
        g.setFieldEntity(f);
        g.setStartTime(start);
        g.setStatus(status);
        TournamentEvent e = new TournamentEvent();
        g.setEvent(e);
        return g;
    }

    /** Entity ids are managed by JPA — reflect-set for pure-unit tests. */
    private static void setId(Object entity, Long id) {
        try {
            Class<?> c = entity.getClass();
            while (c != null) {
                try {
                    java.lang.reflect.Field f = c.getDeclaredField("id");
                    f.setAccessible(true);
                    f.set(entity, id);
                    return;
                } catch (NoSuchFieldException ignored) {
                    c = c.getSuperclass();
                }
            }
            throw new IllegalStateException("id field not found on " + entity.getClass());
        } catch (ReflectiveOperationException ex) {
            throw new RuntimeException(ex);
        }
    }
}
