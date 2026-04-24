package com.dtached.event.infrastructure.repository;

import com.dtached.event.domain.entity.Game;
import com.dtached.event.domain.entity.TournamentEvent;
import com.dtached.team.domain.entity.Team;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.test.context.TestPropertySource;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * {@link DataJpaTest} slice test for the K.6 schedule-completion aggregate query
 * added to {@link GameRepository} (issue #839).
 *
 * <p>Flyway is disabled and the schema is rebuilt from entities via
 * {@code create-drop} so PostgreSQL-only Flyway migrations are skipped and
 * H2 can execute the aggregate queries against its in-memory schema.
 *
 * <p>Only {@link GameRepository#scheduleCompletionByEvent()} is exercised here.
 * Soft-delete and standard repository behaviour is covered by the companion
 * {@link GameRepositoryTest}.
 */
@DataJpaTest
@TestPropertySource(properties = {
        "spring.flyway.enabled=false",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
class GameRepositoryScheduleSliceTest {

    @Autowired private TestEntityManager em;
    @Autowired private GameRepository repository;

    // ─── helpers ───

    private TournamentEvent persistEvent(String name) {
        return em.persist(TournamentEvent.builder()
                .name(name)
                .startDate(LocalDate.now().plusDays(7))
                .endDate(LocalDate.now().plusDays(8))
                .build());
    }

    private Team persistTeam(String name) {
        return em.persist(Team.builder().name(name).build());
    }

    private Game.GameBuilder baseGame(Team home, Team away) {
        return Game.builder().homeTeam(home).awayTeam(away);
    }

    // ─── scheduleCompletionByEvent ───

    /**
     * One event, two games: one with startTime set (scheduled), one without.
     * Expect a single row with totalGames=2, scheduledGames=1.
     */
    @Test
    void scheduleCompletionByEvent_countsScheduledVsTotal() {
        TournamentEvent event = persistEvent("Spring Cup");
        Team home = persistTeam("Alpha");
        Team away = persistTeam("Beta");

        // Scheduled: startTime set, status defaults to "scheduled"
        em.persist(baseGame(home, away)
                .event(event)
                .startTime(LocalDateTime.now().plusHours(1))
                .build());

        // Not scheduled: no startTime
        em.persist(baseGame(home, away)
                .event(event)
                .build());

        em.flush();
        em.clear();

        List<Object[]> rows = repository.scheduleCompletionByEvent();

        assertThat(rows).hasSize(1);
        Object[] row = rows.get(0);
        assertThat(((Number) row[0]).longValue()).as("eventId").isEqualTo(event.getId());
        assertThat(row[1]).as("eventName").isEqualTo("Spring Cup");
        assertThat(((Number) row[2]).longValue()).as("totalGames").isEqualTo(2L);
        assertThat(((Number) row[3]).longValue()).as("scheduledGames").isEqualTo(1L);
    }

    /**
     * Games with status='postponed' and a non-null startTime must NOT count as
     * scheduled (status exclusion check).
     */
    @Test
    void scheduleCompletionByEvent_postponedGamesAreNotScheduled() {
        TournamentEvent event = persistEvent("Summer Bowl");
        Team home = persistTeam("Gamma");
        Team away = persistTeam("Delta");

        // Would-be-scheduled but status is postponed
        em.persist(baseGame(home, away)
                .event(event)
                .startTime(LocalDateTime.now().plusHours(2))
                .status("postponed")
                .build());

        // Properly scheduled
        em.persist(baseGame(home, away)
                .event(event)
                .startTime(LocalDateTime.now().plusHours(4))
                .build());

        em.flush();
        em.clear();

        List<Object[]> rows = repository.scheduleCompletionByEvent();

        assertThat(rows).hasSize(1);
        Object[] row = rows.get(0);
        assertThat(((Number) row[2]).longValue()).as("totalGames").isEqualTo(2L);
        assertThat(((Number) row[3]).longValue())
                .as("postponed game must not count as scheduled")
                .isEqualTo(1L);
    }

    /**
     * Games with no event association (event=null) fall into a null-event bucket.
     * The ORDER BY expression must place the named-event bucket before the null bucket.
     */
    @Test
    void scheduleCompletionByEvent_nullEventBucketOrderedLast() {
        TournamentEvent event = persistEvent("Fall Classic");
        Team home = persistTeam("Epsilon");
        Team away = persistTeam("Zeta");

        // Linked game (scheduled)
        em.persist(baseGame(home, away)
                .event(event)
                .startTime(LocalDateTime.now().plusHours(1))
                .build());

        // Unlinked game (no event, scheduled)
        em.persist(baseGame(home, away)
                .startTime(LocalDateTime.now().plusHours(2))
                .build());

        em.flush();
        em.clear();

        List<Object[]> rows = repository.scheduleCompletionByEvent();

        assertThat(rows).as("must return exactly 2 buckets: event + null").hasSize(2);

        // First row: named-event bucket
        Object[] eventBucket = rows.get(0);
        assertThat(eventBucket[0]).as("event bucket eventId must be non-null").isNotNull();
        assertThat(((Number) eventBucket[0]).longValue()).isEqualTo(event.getId());
        assertThat(eventBucket[1]).as("event bucket eventName").isEqualTo("Fall Classic");
        assertThat(((Number) eventBucket[2]).longValue()).as("event bucket totalGames").isEqualTo(1L);
        assertThat(((Number) eventBucket[3]).longValue()).as("event bucket scheduledGames").isEqualTo(1L);

        // Second row: null-event bucket
        Object[] nullBucket = rows.get(1);
        assertThat(nullBucket[0]).as("null bucket eventId must be null").isNull();
        assertThat(nullBucket[1]).as("null bucket eventName must be null").isNull();
        assertThat(((Number) nullBucket[2]).longValue()).as("null bucket totalGames").isEqualTo(1L);
        assertThat(((Number) nullBucket[3]).longValue()).as("null bucket scheduledGames").isEqualTo(1L);
    }
}
