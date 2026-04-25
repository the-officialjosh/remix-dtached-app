package com.dtached.event.infrastructure.repository;

import com.dtached.event.domain.entity.Venue;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * JPA repository for {@link Venue}. Soft-deleted rows are filtered by the
 * class-level {@code @SQLRestriction("deleted_at IS NULL")} on the entity.
 */
@Repository
public interface VenueRepository extends JpaRepository<Venue, Long> {

    /**
     * Returns one row per venue with its current count of live (non-deleted)
     * fields. Powers the admin venue list which shows "{name} — N fields"
     * without an N+1 round trip.
     *
     * <p>The LEFT JOIN ensures venues with zero fields appear with count 0.
     * Result shape: {@code Object[]{Long venueId, Long fieldCount}}.
     */
    @Query("""
            SELECT v.id, COUNT(f.id)
              FROM Venue v
              LEFT JOIN Field f ON f.venue.id = v.id
             GROUP BY v.id
            """)
    List<Object[]> countFieldsPerVenue();
}
