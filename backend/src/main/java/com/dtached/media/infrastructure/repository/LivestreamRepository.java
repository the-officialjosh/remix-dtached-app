package com.dtached.media.infrastructure.repository;

import com.dtached.media.domain.entity.Livestream;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface LivestreamRepository extends JpaRepository<Livestream, Long> {

    List<Livestream> findByGame_IdOrderByStartsAtDesc(Long gameId);

    List<Livestream> findByEvent_IdOrderByStartsAtDesc(Long eventId);

    /**
     * Current live broadcasts, sorted by start time (most-recently-started first).
     * Exists as a custom JPQL so we can widen it later (e.g. include "starting
     * soon" within a window) without every caller having to change.
     */
    @Query("SELECT l FROM Livestream l WHERE l.isLive = true ORDER BY l.startsAt DESC")
    List<Livestream> findLiveNow();
}
