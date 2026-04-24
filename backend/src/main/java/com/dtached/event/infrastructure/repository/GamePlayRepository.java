package com.dtached.event.infrastructure.repository;

import com.dtached.event.domain.entity.GamePlay;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

/**
 * Read/write access for play-by-play entries (plan C.9 / #777). The
 * timeline is never mutated — correction flow (C.11) appends reversal
 * rows instead.
 */
public interface GamePlayRepository extends JpaRepository<GamePlay, Long> {

    /** Chronological play feed for a game. Newest plays come last. */
    List<GamePlay> findByGameIdOrderByCreatedAtAsc(Long gameId);

    /** Plays within a specific period, newest first — powers per-period drawers. */
    List<GamePlay> findByGameIdAndPeriodOrderByCreatedAtDesc(Long gameId, int period);
}
