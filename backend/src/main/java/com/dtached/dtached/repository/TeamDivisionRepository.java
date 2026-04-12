package com.dtached.dtached.repository;

import com.dtached.dtached.model.TeamDivision;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface TeamDivisionRepository extends JpaRepository<TeamDivision, Long> {
    List<TeamDivision> findByTeamId(Long teamId);
    List<TeamDivision> findByTeamIdAndStatus(Long teamId, String status);
    Optional<TeamDivision> findByPlayerInviteCode(String playerInviteCode);
    Optional<TeamDivision> findByCoachInviteCode(String coachInviteCode);

    @Modifying
    @Query("UPDATE TeamDivision d SET d.playerCodeUseCount = d.playerCodeUseCount + 1 WHERE d.id = :divId AND d.playerCodeUseCount < d.playerCodeMaxUses")
    int incrementPlayerCodeUseCount(@Param("divId") Long divId);

    @Modifying
    @Query("UPDATE TeamDivision d SET d.coachCodeUseCount = d.coachCodeUseCount + 1 WHERE d.id = :divId AND d.coachCodeUseCount < d.coachCodeMaxUses")
    int incrementCoachCodeUseCount(@Param("divId") Long divId);
}
