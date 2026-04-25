package com.dtached.media.infrastructure.repository;

import com.dtached.event.domain.entity.TournamentEvent;
import com.dtached.media.domain.entity.Media;
import com.dtached.media.domain.entity.MediaVisibility;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.test.context.TestPropertySource;

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * {@link DataJpaTest} slice test for the K.9 media-activity aggregate query
 * added to {@link MediaRepository} (issue #858).
 *
 * <p>Flyway is disabled and the schema is rebuilt from entities via
 * {@code create-drop} so PostgreSQL-only Flyway migrations are skipped and
 * H2 can execute the aggregate queries against its in-memory schema.
 *
 * <p>Only {@link MediaRepository#mediaActivityByEvent()} is exercised here.
 *
 * <p>{@code Media} extends {@code BaseEntity} (not {@code SoftDeletableEntity}),
 * so there is no {@code deleted_at} column and all rows in the table are live.
 * No soft-delete filtering is expected or tested.
 */
@DataJpaTest
@TestPropertySource(properties = {
        "spring.flyway.enabled=false",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
class MediaActivitySliceTest {

    @Autowired private TestEntityManager em;
    @Autowired private MediaRepository repository;

    // ─── helpers ───

    private TournamentEvent persistEvent(String name) {
        return em.persist(TournamentEvent.builder()
                .name(name)
                .startDate(LocalDate.now().plusDays(7))
                .endDate(LocalDate.now().plusDays(8))
                .build());
    }

    private Media.MediaBuilder baseMedia() {
        return Media.builder().url("https://cdn.example.com/test.mp4");
    }

    // ─── mediaActivityByEvent ───

    /**
     * One event with a mix of visibilities: 1 PUBLIC, 1 DRAFT, 1 UNLISTED.
     * Plus one event-less media (DRAFT) that should appear as a null-event bucket.
     * Asserts counts are correct and null-event bucket is sorted last.
     */
    @Test
    void mediaActivityByEvent_countsVisibilityBucketsAndSortsNullEventLast() {
        TournamentEvent event = persistEvent("Spring Cup");

        // Event-linked media
        em.persist(baseMedia().event(event).visibility(MediaVisibility.PUBLIC).build());
        em.persist(baseMedia().event(event).visibility(MediaVisibility.DRAFT).build());
        em.persist(baseMedia().event(event).visibility(MediaVisibility.UNLISTED).build());

        // Event-less media (player/team scoped, no event FK)
        em.persist(baseMedia().visibility(MediaVisibility.DRAFT).build());

        em.flush();
        em.clear();

        List<Object[]> rows = repository.mediaActivityByEvent();

        // Two buckets: named-event bucket + null-event bucket
        assertThat(rows).as("must return exactly 2 buckets: event + null").hasSize(2);

        // First row: named-event bucket
        Object[] eventBucket = rows.get(0);
        assertThat(eventBucket[0]).as("eventId must be non-null").isNotNull();
        assertThat(((Number) eventBucket[0]).longValue()).isEqualTo(event.getId());
        assertThat(eventBucket[1]).as("eventName").isEqualTo("Spring Cup");
        assertThat(((Number) eventBucket[2]).longValue()).as("total").isEqualTo(3L);
        assertThat(((Number) eventBucket[3]).longValue()).as("publishedCount (PUBLIC)").isEqualTo(1L);
        assertThat(((Number) eventBucket[4]).longValue()).as("draftCount (DRAFT)").isEqualTo(1L);
        assertThat(((Number) eventBucket[5]).longValue()).as("unlistedCount (UNLISTED)").isEqualTo(1L);

        // Second row: null-event bucket (sorted last)
        Object[] nullBucket = rows.get(1);
        assertThat(nullBucket[0]).as("null bucket eventId must be null").isNull();
        assertThat(nullBucket[1]).as("null bucket eventName must be null").isNull();
        assertThat(((Number) nullBucket[2]).longValue()).as("null bucket total").isEqualTo(1L);
        assertThat(((Number) nullBucket[3]).longValue()).as("null bucket publishedCount").isEqualTo(0L);
        assertThat(((Number) nullBucket[4]).longValue()).as("null bucket draftCount").isEqualTo(1L);
        assertThat(((Number) nullBucket[5]).longValue()).as("null bucket unlistedCount").isEqualTo(0L);
    }

    /**
     * No media rows at all: query must return an empty list with no NPE.
     */
    @Test
    void mediaActivityByEvent_noMedia_returnsEmptyList() {
        em.flush();
        em.clear();

        List<Object[]> rows = repository.mediaActivityByEvent();

        assertThat(rows).isEmpty();
    }

    /**
     * Two events with different media counts: verifies both buckets are returned
     * and named-event buckets are ordered by eventId ascending before the null bucket.
     */
    @Test
    void mediaActivityByEvent_multipleEvents_orderedByEventIdAscending() {
        TournamentEvent eventA = persistEvent("Alpha Cup");
        TournamentEvent eventB = persistEvent("Beta Bowl");

        em.persist(baseMedia().event(eventA).visibility(MediaVisibility.PUBLIC).build());
        em.persist(baseMedia().event(eventA).visibility(MediaVisibility.DRAFT).build());
        em.persist(baseMedia().event(eventB).visibility(MediaVisibility.PUBLIC).build());
        em.persist(baseMedia().event(eventB).visibility(MediaVisibility.PUBLIC).build());
        em.persist(baseMedia().event(eventB).visibility(MediaVisibility.UNLISTED).build());

        em.flush();
        em.clear();

        List<Object[]> rows = repository.mediaActivityByEvent();

        assertThat(rows).hasSize(2);

        // Ordered by eventId ascending — eventA should come first
        Object[] rowA = rows.get(0);
        assertThat(((Number) rowA[0]).longValue()).isEqualTo(eventA.getId());
        assertThat(((Number) rowA[2]).longValue()).as("eventA total").isEqualTo(2L);
        assertThat(((Number) rowA[3]).longValue()).as("eventA publishedCount").isEqualTo(1L);
        assertThat(((Number) rowA[4]).longValue()).as("eventA draftCount").isEqualTo(1L);
        assertThat(((Number) rowA[5]).longValue()).as("eventA unlistedCount").isEqualTo(0L);

        Object[] rowB = rows.get(1);
        assertThat(((Number) rowB[0]).longValue()).isEqualTo(eventB.getId());
        assertThat(((Number) rowB[2]).longValue()).as("eventB total").isEqualTo(3L);
        assertThat(((Number) rowB[3]).longValue()).as("eventB publishedCount").isEqualTo(2L);
        assertThat(((Number) rowB[4]).longValue()).as("eventB draftCount").isEqualTo(0L);
        assertThat(((Number) rowB[5]).longValue()).as("eventB unlistedCount").isEqualTo(1L);
    }
}
