package com.dtached.player.infrastructure.repository;

import com.dtached.player.domain.entity.PlayerCard;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface PlayerCardRepository extends JpaRepository<PlayerCard, Long> {
    Optional<PlayerCard> findByPlayerId(Long playerId);

    /** Batch-load cards for many players in one query (avoids the getPlayerTeams N+1). */
    List<PlayerCard> findByPlayerIdIn(Collection<Long> playerIds);
}
