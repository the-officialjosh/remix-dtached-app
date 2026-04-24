package com.dtached.event.infrastructure.repository;

import com.dtached.event.domain.entity.BracketCorrection;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * Repository for {@link BracketCorrection}.
 *
 * <p>Issue #811 — Tournament v2 B.14.
 */
@Repository
public interface BracketCorrectionRepository extends JpaRepository<BracketCorrection, Long> {

    List<BracketCorrection> findByBracketNodeIdOrderByCreatedAtDesc(Long bracketNodeId);
}
