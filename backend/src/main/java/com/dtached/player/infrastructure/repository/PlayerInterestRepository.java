package com.dtached.player.infrastructure.repository;

import com.dtached.player.domain.entity.PlayerInterest;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface PlayerInterestRepository extends JpaRepository<PlayerInterest, Long> {

    List<PlayerInterest> findByTeamIdAndDirection(Long teamId, String direction);

    List<PlayerInterest> findByPlayerIdAndDirection(Long playerId, String direction);

    Optional<PlayerInterest> findByTeamIdAndPlayerIdAndDirection(Long teamId, Long playerId, String direction);

    /** All interests by status — JOIN FETCH prevents LazyInitializationException in DTO mappers */
    @Query("SELECT i FROM PlayerInterest i JOIN FETCH i.team JOIN FETCH i.player WHERE i.status = :status")
    List<PlayerInterest> findByStatus(String status);

    /** Find players where both sides expressed interest (mutual matches) */
    @Query("""
        SELECT i FROM PlayerInterest i
        JOIN FETCH i.team
        JOIN FETCH i.player
        WHERE i.status = 'PENDING'
        AND EXISTS (
            SELECT 1 FROM PlayerInterest j
            WHERE j.team = i.team AND j.player = i.player
            AND j.direction <> i.direction
            AND j.status = 'PENDING'
        )
    """)
    List<PlayerInterest> findMutualMatches();

    /** All interests involving a player — JOIN FETCH prevents LazyInitializationException */
    @Query("SELECT i FROM PlayerInterest i JOIN FETCH i.team JOIN FETCH i.player WHERE i.player.id = :playerId")
    List<PlayerInterest> findByPlayerId(Long playerId);

    /** All interests from a team — JOIN FETCH prevents LazyInitializationException */
    @Query("SELECT i FROM PlayerInterest i JOIN FETCH i.team JOIN FETCH i.player WHERE i.team.id = :teamId")
    List<PlayerInterest> findByTeamId(Long teamId);
}
