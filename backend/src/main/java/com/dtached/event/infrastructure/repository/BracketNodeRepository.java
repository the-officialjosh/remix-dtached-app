package com.dtached.event.infrastructure.repository;

import com.dtached.event.domain.entity.BracketNode;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * Repository for {@link BracketNode}.
 *
 * <p>Issue #756 — Tournament v2 B.7.
 */
@Repository
public interface BracketNodeRepository extends JpaRepository<BracketNode, Long> {

    List<BracketNode> findByBracketIdOrderByRoundAscPositionInRoundAsc(Long bracketId);

    Optional<BracketNode> findByBracketIdAndNodeNumber(Long bracketId, Integer nodeNumber);

    List<BracketNode> findByGameId(Long gameId);
}
