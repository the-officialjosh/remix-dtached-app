package com.dtached.media.infrastructure.repository;

import com.dtached.media.domain.entity.PlayerHighlight;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface PlayerHighlightRepository extends JpaRepository<PlayerHighlight, Long> {

    /**
     * Highlights ordered with featured pinned first, then by manual order index.
     * Soft-delete filter applies via {@code @SQLRestriction} on the entity.
     */
    List<PlayerHighlight> findByPlayer_IdOrderByIsFeaturedDescOrderIndexAsc(Long playerId);

    Optional<PlayerHighlight> findByPlayer_IdAndMedia_Id(Long playerId, Long mediaId);

    boolean existsByPlayer_IdAndMedia_Id(Long playerId, Long mediaId);
}
