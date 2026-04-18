package com.dtached.media.infrastructure.repository;

import com.dtached.media.domain.entity.Media;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface MediaRepository extends JpaRepository<Media, Long> {
    List<Media> findByPlayerId(Long playerId);
    List<Media> findByTeamId(Long teamId);
    List<Media> findByEventId(Long eventId);
    List<Media> findAllByOrderByUploadedAtDesc();
}
