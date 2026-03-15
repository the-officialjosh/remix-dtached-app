package com.dtached.dtached.repository;

import com.dtached.dtached.model.PlayerCard;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface PlayerCardRepository extends JpaRepository<PlayerCard, Long> {
    Optional<PlayerCard> findByPlayerId(Long playerId);
}
