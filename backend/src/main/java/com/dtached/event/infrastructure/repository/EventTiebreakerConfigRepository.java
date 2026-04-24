package com.dtached.event.infrastructure.repository;

import com.dtached.event.domain.entity.EventTiebreakerConfig;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

/**
 * Repository for {@link EventTiebreakerConfig}. Soft-delete filtering
 * is enforced at the entity level.
 *
 * <p>Issue #740 — Tournament v2 B.3.
 */
public interface EventTiebreakerConfigRepository extends JpaRepository<EventTiebreakerConfig, Long> {

    Optional<EventTiebreakerConfig> findByEventId(Long eventId);
}
