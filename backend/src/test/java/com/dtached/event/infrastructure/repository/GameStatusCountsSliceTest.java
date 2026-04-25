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
 * {@link DataJpaTest} slice test for the K.7 game-status-counts aggregate query
 * added to {@link GameRepository} (issue #844).
 *
 * <p>Flyway is disabled and the schema is rebuilt from entities via
 * {@code create-drop} so PostgreSQL-only Flyway migrations are skipped and
 * H2 can execute the aggregate queries against its in-memory schema.
 *
 * <p>Only {@link GameRepository#gameStatusCountsByEvent()} is exercised here.
 * Schedule completion behaviour is covered by {@link GameRepositoryScheduleSliceTest}.
 */
@DataJpaTest
@TestPropertySource(properties = {
        "spring.flyway.enabled=false",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
class GameStatusCountsSliceTest {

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

    // ─── gameStatusCountsByEvent ───

    /**
     * One event, 8 games covering all statuses (including mixed case):
     * - "scheduled" (lowercase default — tests UPPER() normalisation)
     * - "LIVE"
     * - "HALFTIME"
     * - "FINAL"
     * - "FORFEIT"
     * - "POSTPONED"
     * - "CANCELLED"
     * - "NO_CONTEST"
     *
     * Expected: total=8, live=2 (LIVE+HALFTIME), final=3 (FINAL+FORFEIT+NO_CONTEST),
     *           postponed=1, cancelled=1, scheduled=1.
     */
    @Test
    void gameStatusCountsByEvent_countsAllStatusBuckets() {
        TournamentEvent event = persistEvent("Spring Cup");
        Team home = persistTeam("Alpha");
        Team away = persistTeam("Beta");

        em.persist(baseGame(home, away).event(event).status("scheduled").build());   // lowercase default
        em.persist(baseGame(home, away).event(event).status("LIVE").build());
        em.persist(baseGame(home, away).event(event).status("HALFTIME").build());
        em.persist(baseGame(home, away).event(event).status("FINAL").build());
        em.persist(baseGame(home, away).event(event).status("FORFEIT").build());
        em.persist(baseGame(home, away).event(event).status("POSTPONED").build());
        em.persist(baseGame(home, away).event(event).status("CANCELLED").build());
        em.persist(baseGame(home, away).event(event).status("NO_CONTEST").build());

        em.flush();
        em.clear();

        List<Object[]> rows = repository.gameStatusCountsByEvent();

        assertThat(rows).hasSize(1);
        Object[] row = rows.get(0);

        assertThat(((Number) row[0]).longValue()).as("eventId").isEqualTo(event.getId());
        assertThat(row[1]).as("eventName").isEqualTo("Spring Cup");
        assertThat(((Number) row[2]).longValue()).as("total").isEqualTo(8L);
        assertThat(((Number) row[3]).longValue()).as("liveCount (LIVE+HALFTIME)").isEqualTo(2L);
        assertThat(((Number) row[4]).longValue()).as("finalCount (FINAL+FORFEIT+NO_CONTEST)").isEqualTo(3L);
        assertThat(((Number) row[5]).longValue()).as("postponedCount").isEqualTo(1L);
        assertThat(((Number) row[6]).longValue()).as("cancelledCount").isEqualTo(1L);
        assertThat(((Number) row[7]).longValue()).as("scheduledCount").isEqualTo(1L);
    }

    /**
     * Games with no event association (event=null) fall into a null-event bucket.
     * The ORDER BY expression must place named-event buckets before the null bucket.
     */
    @Test
    void gameStatusCountsByEvent_nullEventBucketOrderedLast() {
        TournamentEvent event = persistEvent("Fall Classic");
        Team home = persistTeam("Gamma");
        Team away = persistTeam("Delta");

        // Named-event game (SCHEDULED)
        em.persist(baseGame(home, away).event(event).status("SCHEDULED").build());

        // Unlinked game (FINAL)
        em.persist(baseGame(home, away).status("FINAL").build());

        em.flush();
        em.clear();

        List<Object[]> rows = repository.gameStatusCountsByEvent();

        assertThat(rows).as("must return exactly 2 buckets: event + null").hasSize(2);

        // First row: named-event bucket
        Object[] eventBucket = rows.get(0);
        assertThat(eventBucket[0]).as("event bucket eventId must be non-null").isNotNull();
        assertThat(((Number) eventBucket[0]).longValue()).isEqualTo(event.getId());
        assertThat(eventBucket[1]).as("event bucket eventName").isEqualTo("Fall Classic");
        assertThat(((Number) eventBucket[2]).longValue()).as("event total").isEqualTo(1L);
        assertThat(((Number) eventBucket[7]).longValue()).as("event scheduled").isEqualTo(1L);

        // Second row: null-event bucket
        Object[] nullBucket = rows.get(1);
        assertThat(nullBucket[0]).as("null bucket eventId must be null").isNull();
        assertThat(nullBucket[1]).as("null bucket eventName must be null").isNull();
        assertThat(((Number) nullBucket[2]).longValue()).as("null bucket total").isEqualTo(1L);
        assertThat(((Number) nullBucket[4]).longValue()).as("null bucket finalCount").isEqualTo(1L);
    }

    /**
     * A soft-deleted game (deletedAt set) must be excluded from the aggregate
     * because the {@code @SQLRestriction("deleted_at IS NULL")} on {@link Game}
     * is honoured by all Hibernate queries including JPQL aggregates.
     */
    @Test
    void gameStatusCountsByEvent_softDeletedGameExcluded() {
        TournamentEvent event = persistEvent("Summer Bowl");
        Team home = persistTeam("Epsilon");
        Team away = persistTeam("Zeta");

        // Active game
        em.persist(baseGame(home, away).event(event).status("SCHEDULED").build());

        // Soft-deleted game
        em.persist(baseGame(home, away).event(event).status("FINAL")
                .deletedAt(LocalDateTime.now().minusDays(1))
                .build());

        em.flush();
        em.clear();

        List<Object[]> rows = repository.gameStatusCountsByEvent();

        assertThat(rows).hasSize(1);
        Object[] row = rows.get(0);

        assertThat(((Number) row[2]).longValue())
                .as("soft-deleted game must not be counted — total must be 1")
                .isEqualTo(1L);
        assertThat(((Number) row[4]).longValue())
                .as("soft-deleted FINAL game must not appear in finalCount")
                .isEqualTo(0L);
        assertThat(((Number) row[7]).longValue())
                .as("only the active SCHEDULED game is counted")
                .isEqualTo(1L);
    }
}
