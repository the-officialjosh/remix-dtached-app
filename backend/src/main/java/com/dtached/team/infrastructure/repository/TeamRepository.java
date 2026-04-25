package com.dtached.team.infrastructure.repository;

import com.dtached.team.domain.entity.Team;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import com.dtached.player.domain.entity.Player;

@Repository
public interface TeamRepository extends JpaRepository<Team, Long> {
    List<Team> findByType(String type);
    List<Team> findByStatus(String status);
    Optional<Team> findByTeamTag(String teamTag);
    Optional<Team> findBySlug(String slug);
    boolean existsByNameIgnoreCase(String name);
    long countByStatus(String status);

    @Query("SELECT t FROM Team t WHERE t.status = 'APPROVED' AND NOT EXISTS (SELECT p FROM Player p WHERE p.team = t)")
    List<Team> findApprovedTeamsWithNoPlayers();
}
