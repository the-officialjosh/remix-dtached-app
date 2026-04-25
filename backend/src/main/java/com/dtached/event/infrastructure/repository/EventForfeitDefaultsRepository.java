package com.dtached.event.infrastructure.repository;

import com.dtached.event.domain.entity.EventForfeitDefaults;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

/**
 * Repository for {@link EventForfeitDefaults}. Soft-delete filtering is
 * enforced at the entity level via {@code @SQLRestriction}.
 *
 * <p>Issue #744 — Tournament v2 B.4.
 */
public interface EventForfeitDefaultsRepository extends JpaRepository<EventForfeitDefaults, Long> {

    Optional<EventForfeitDefaults> findByEventId(Long eventId);
}
