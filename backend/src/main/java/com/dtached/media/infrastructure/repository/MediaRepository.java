package com.dtached.media.infrastructure.repository;

import com.dtached.media.domain.entity.Media;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface MediaRepository extends JpaRepository<Media, Long> {
    List<Media> findByPlayerId(Long playerId);
    List<Media> findByTeamId(Long teamId);
    List<Media> findByEventId(Long eventId);
    List<Media> findAllByOrderByUploadedAtDesc();

    /**
     * Aggregates media visibility counts grouped by event.
     *
     * <p>Each row contains:
     * {@code [eventId, eventName, total, publishedCount, draftCount, unlistedCount]}.
     *
     * <p>Uses a LEFT JOIN so media not linked to any event (player-scoped or
     * team-scoped) surfaces as a single null-event bucket. That bucket is ordered
     * last; named-event buckets are ordered by {@code eventId} ascending.
     *
     * <p>{@code Media} extends {@code BaseEntity} (not {@code SoftDeletableEntity})
     * and therefore has no {@code deleted_at} column. There is no
     * {@code @SQLRestriction} on this entity — all rows in the table are live and
     * included in this aggregate.
     */
    @Query("""
        SELECT m.event.id, m.event.name,
               COUNT(m),
               SUM(CASE WHEN m.visibility = com.dtached.media.domain.entity.MediaVisibility.PUBLIC THEN 1 ELSE 0 END),
               SUM(CASE WHEN m.visibility = com.dtached.media.domain.entity.MediaVisibility.DRAFT THEN 1 ELSE 0 END),
               SUM(CASE WHEN m.visibility = com.dtached.media.domain.entity.MediaVisibility.UNLISTED THEN 1 ELSE 0 END)
        FROM Media m
        LEFT JOIN m.event e
        GROUP BY e.id, e.name
        ORDER BY CASE WHEN e.id IS NULL THEN 1 ELSE 0 END, e.id
    """)
    List<Object[]> mediaActivityByEvent();
}
