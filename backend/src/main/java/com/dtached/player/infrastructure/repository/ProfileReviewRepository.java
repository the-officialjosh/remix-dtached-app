package com.dtached.player.infrastructure.repository;

import com.dtached.player.domain.entity.ProfileReview;
import com.dtached.player.domain.enums.ProfileReviewStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ProfileReviewRepository extends JpaRepository<ProfileReview, Long> {

    @EntityGraph(attributePaths = {"player", "player.team", "reviewedBy"})
    Page<ProfileReview> findByStatus(ProfileReviewStatus status, Pageable pageable);

    @EntityGraph(attributePaths = {"player", "player.team", "reviewedBy"})
    Page<ProfileReview> findAllBy(Pageable pageable);

    List<ProfileReview> findByPlayerIdOrderBySubmittedAtDesc(Long playerId);

    Optional<ProfileReview> findFirstByPlayerIdOrderBySubmittedAtDesc(Long playerId);
}
