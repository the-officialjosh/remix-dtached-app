package com.dtached.event.infrastructure.repository;

import com.dtached.event.domain.entity.Game;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface GameRepository extends JpaRepository<Game, Long> {

    @EntityGraph(attributePaths = {"homeTeam", "awayTeam", "event", "division", "fieldEntity"})
    List<Game> findByType(String type);

    @EntityGraph(attributePaths = {"homeTeam", "awayTeam", "event", "division", "fieldEntity"})
    List<Game> findByStatus(String status);

    long countByStatus(String status);

    @EntityGraph(attributePaths = {"homeTeam", "awayTeam", "event", "division", "fieldEntity"})
    List<Game> findByTypeAndStatus(String type, String status);

    @EntityGraph(attributePaths = {"homeTeam", "awayTeam", "event", "division", "fieldEntity"})
    List<Game> findByHomeTeamIdOrAwayTeamId(Long homeTeamId, Long awayTeamId);
}
