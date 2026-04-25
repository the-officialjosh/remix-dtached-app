package com.dtached.player.infrastructure.repository;

import com.dtached.player.domain.entity.PlayerPrivacy;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface PlayerPrivacyRepository extends JpaRepository<PlayerPrivacy, Long> {
    Optional<PlayerPrivacy> findByPlayerId(Long playerId);
}
