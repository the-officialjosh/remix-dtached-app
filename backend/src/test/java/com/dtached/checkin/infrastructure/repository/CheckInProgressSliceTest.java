package com.dtached.checkin.infrastructure.repository;

import com.dtached.checkin.domain.entity.CheckInStatus;
import com.dtached.checkin.domain.entity.EventCheckIn;
import com.dtached.event.domain.entity.TournamentEvent;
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
 * {@link DataJpaTest} slice test for the K.8 check-in-progress aggregate query
 * added to {@link EventCheckInRepository} (issue #852).
 *
 * <p>Flyway is disabled and the schema is rebuilt from entities via
 * {@code create-drop} so PostgreSQL-only Flyway migrations are skipped and
 * H2 can execute the native aggregate query against its in-memory schema.
 *
 * <p>Only {@link EventCheckInRepository#checkInProgressByEvent()} is exercised
 * here. Basic repository behaviour is covered by the H.7/H.8 tests.
 */
@DataJpaTest
@TestPropertySource(properties = {
        "spring.flyway.enabled=false",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
class CheckInProgressSliceTest {

    @Autowired private TestEntityManager em;
    @Autowired private EventCheckInRepository repository;

    // ─── helpers ───

    private TournamentEvent persistEvent(String name) {
        return em.persist(TournamentEvent.builder()
                .name(name)
                .startDate(LocalDate.now().plusDays(7))
                .endDate(LocalDate.now().plusDays(8))
                .build());
    }

    private EventCheckIn.EventCheckInBuilder<?, ?> baseRow(Long eventId, long playerSeed) {
        return EventCheckIn.builder()
                .eventId(eventId)
                .playerId(playerSeed)
                .teamId(playerSeed * 10)
                .divisionId(playerSeed * 100);
    }

    // ─── checkInProgressByEvent ───

    /**
     * Single event with a mix of statuses: 2 CHECKED_IN, 1 PENDING, 1 FLAGGED, 1 DENIED.
     * expectedCount=5, checkedInCount=2; outstanding (PENDING+FLAGGED+DENIED) is
     * derived in the service as expected - checkedIn = 3.
     */
    @Test
    void checkInProgressByEvent_countsPerStatus() {
        TournamentEvent event = persistEvent("Spring Cup");

        em.persist(baseRow(event.getId(), 1L).status(CheckInStatus.CHECKED_IN).build());
        em.persist(baseRow(event.getId(), 2L).status(CheckInStatus.CHECKED_IN).build());
        em.persist(baseRow(event.getId(), 3L).status(CheckInStatus.PENDING).build());
        em.persist(baseRow(event.getId(), 4L).status(CheckInStatus.FLAGGED).build());
        em.persist(baseRow(event.getId(), 5L).status(CheckInStatus.DENIED).build());

        em.flush();
        em.clear();

        List<Object[]> rows = repository.checkInProgressByEvent();

        assertThat(rows).hasSize(1);
        Object[] row = rows.get(0);
        assertThat(((Number) row[0]).longValue()).as("eventId").isEqualTo(event.getId());
        assertThat(row[1]).as("eventName").isEqualTo("Spring Cup");
        assertThat(((Number) row[2]).longValue()).as("expectedCount = total rows").isEqualTo(5L);
        assertThat(((Number) row[3]).longValue()).as("checkedInCount = CHECKED_IN only").isEqualTo(2L);
    }

    /** No check-in rows at all: query must return an empty list with no NPE. */
    @Test
    void checkInProgressByEvent_noRows_returnsEmptyList() {
        em.flush();
        em.clear();

        List<Object[]> rows = repository.checkInProgressByEvent();

        assertThat(rows).isEmpty();
    }

    /**
     * Two events with different counts; named-event buckets must be ordered by
     * eventId ascending. Verifies the {@code ORDER BY CASE WHEN e.id IS NULL ...}
     * ordering on real (non-null) event ids.
     */
    @Test
    void checkInProgressByEvent_multipleEvents_orderedByEventIdAscending() {
        TournamentEvent eventA = persistEvent("Alpha Cup");
        TournamentEvent eventB = persistEvent("Beta Bowl");

        // Event A: 3 rows, 2 checked-in
        em.persist(baseRow(eventA.getId(), 11L).status(CheckInStatus.CHECKED_IN).build());
        em.persist(baseRow(eventA.getId(), 12L).status(CheckInStatus.CHECKED_IN).build());
        em.persist(baseRow(eventA.getId(), 13L).status(CheckInStatus.PENDING).build());

        // Event B: 2 rows, 0 checked-in
        em.persist(baseRow(eventB.getId(), 21L).status(CheckInStatus.PENDING).build());
        em.persist(baseRow(eventB.getId(), 22L).status(CheckInStatus.FLAGGED).build());

        em.flush();
        em.clear();

        List<Object[]> rows = repository.checkInProgressByEvent();

        assertThat(rows).hasSize(2);

        Object[] rowA = rows.get(0);
        assertThat(((Number) rowA[0]).longValue()).isEqualTo(eventA.getId());
        assertThat(((Number) rowA[2]).longValue()).as("eventA total").isEqualTo(3L);
        assertThat(((Number) rowA[3]).longValue()).as("eventA checkedIn").isEqualTo(2L);

        Object[] rowB = rows.get(1);
        assertThat(((Number) rowB[0]).longValue()).isEqualTo(eventB.getId());
        assertThat(((Number) rowB[2]).longValue()).as("eventB total").isEqualTo(2L);
        assertThat(((Number) rowB[3]).longValue()).as("eventB checkedIn").isEqualTo(0L);
    }

    /**
     * Soft-deleted rows must be excluded from the aggregate. The native query
     * restates {@code WHERE deleted_at IS NULL} to mirror the entity-level
     * {@link org.hibernate.annotations.SQLRestriction}.
     */
    @Test
    void checkInProgressByEvent_excludesSoftDeletedRows() {
        TournamentEvent event = persistEvent("Winter Classic");

        em.persist(baseRow(event.getId(), 1L).status(CheckInStatus.CHECKED_IN).build());
        em.persist(baseRow(event.getId(), 2L).status(CheckInStatus.PENDING).build());
        // Soft-deleted row — must NOT appear in the aggregate.
        em.persist(baseRow(event.getId(), 3L)
                .status(CheckInStatus.CHECKED_IN)
                .deletedAt(LocalDateTime.now())
                .build());

        em.flush();
        em.clear();

        List<Object[]> rows = repository.checkInProgressByEvent();

        assertThat(rows).hasSize(1);
        Object[] row = rows.get(0);
        assertThat(((Number) row[2]).longValue())
                .as("expectedCount excludes soft-deleted rows").isEqualTo(2L);
        assertThat(((Number) row[3]).longValue())
                .as("checkedInCount excludes soft-deleted CHECKED_IN row").isEqualTo(1L);
    }
}
