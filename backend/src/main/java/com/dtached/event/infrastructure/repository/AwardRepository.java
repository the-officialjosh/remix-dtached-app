package com.dtached.event.infrastructure.repository;

import com.dtached.event.domain.entity.Award;
import com.dtached.event.domain.enums.AwardType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * Repository for {@link Award}. Soft-deletes filtered by SQLRestriction on
 * the SoftDeletableEntity superclass.
 *
 * <p>References issue #835 — Tournament v2 E.10.
 */
@Repository
public interface AwardRepository extends JpaRepository<Award, Long> {

    @Query("""
            SELECT a FROM Award a
            JOIN FETCH a.player
            LEFT JOIN FETCH a.team
            LEFT JOIN FETCH a.game
            LEFT JOIN FETCH a.division
            WHERE a.event.id = :eventId
            ORDER BY a.awardedAt DESC
            """)
    List<Award> findByEventIdHydrated(@Param("eventId") Long eventId);

    @Query("""
            SELECT a FROM Award a
            JOIN FETCH a.event
            LEFT JOIN FETCH a.team
            LEFT JOIN FETCH a.game
            WHERE a.player.id = :playerId
            ORDER BY a.awardedAt DESC
            """)
    List<Award> findByPlayerIdHydrated(@Param("playerId") Long playerId);

    Optional<Award> findByEventIdAndAwardTypeAndPlayerId(
            Long eventId, AwardType awardType, Long playerId);
}
