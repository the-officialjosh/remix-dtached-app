package com.dtached.event.infrastructure.repository;

import com.dtached.event.domain.entity.Bracket;
import com.dtached.event.domain.enums.BracketType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * Repository for {@link Bracket}.
 *
 * <p>Issue #756 — Tournament v2 B.7.
 */
@Repository
public interface BracketRepository extends JpaRepository<Bracket, Long> {

    List<Bracket> findByEventId(Long eventId);

    Optional<Bracket> findByEventIdAndBracketType(Long eventId, BracketType bracketType);
}
