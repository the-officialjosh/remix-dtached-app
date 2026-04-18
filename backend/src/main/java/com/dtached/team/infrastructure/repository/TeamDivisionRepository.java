package com.dtached.team.infrastructure.repository;

import com.dtached.team.domain.entity.TeamDivision;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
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

    /**
     * Acquires a pessimistic write lock on the division row before any increment
     * operation. Must be called within an active transaction; callers should invoke
     * this immediately before {@link #incrementPlayerCodeUseCount} or
     * {@link #incrementCoachCodeUseCount} to prevent lost updates under concurrent
     * redemptions.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT d FROM TeamDivision d WHERE d.id = :id")
    Optional<TeamDivision> findByIdWithPessimisticWriteLock(@Param("id") Long id);

    @Modifying
    @Query("UPDATE TeamDivision d SET d.playerCodeUseCount = d.playerCodeUseCount + 1 WHERE d.id = :divId AND d.playerCodeUseCount < d.playerCodeMaxUses")
    int incrementPlayerCodeUseCount(@Param("divId") Long divId);

    @Modifying
    @Query("UPDATE TeamDivision d SET d.coachCodeUseCount = d.coachCodeUseCount + 1 WHERE d.id = :divId AND d.coachCodeUseCount < d.coachCodeMaxUses")
    int incrementCoachCodeUseCount(@Param("divId") Long divId);
}
