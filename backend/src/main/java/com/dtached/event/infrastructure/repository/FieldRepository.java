package com.dtached.event.infrastructure.repository;

import com.dtached.event.domain.entity.Field;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface FieldRepository extends JpaRepository<Field, Long> {

    /** Legacy event-scoped lookup. Used by pre-A.8 callers. */
    List<Field> findByEventId(Long eventId);

    /**
     * Venue-scoped lookup ordered by {@code field_number} ascending so the
     * admin grid shows "Field 1, Field 2, …" in numeric order. Soft-deleted
     * rows are filtered by the {@code @SQLRestriction} on {@link Field}.
     */
    List<Field> findByVenueIdOrderByFieldNumberAsc(Long venueId);
}
