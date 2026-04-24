package com.dtached.event.infrastructure.repository;

import com.dtached.event.domain.entity.GameScoreCorrection;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface GameScoreCorrectionRepository extends JpaRepository<GameScoreCorrection, Long> {

    /** Idempotency lookup — same user + key returns the prior correction. */
    Optional<GameScoreCorrection> findByCorrectedBy_IdAndIdempotencyKey(Long userId, String idempotencyKey);

    List<GameScoreCorrection> findByGame_IdOrderByCreatedAtDesc(Long gameId);
}
