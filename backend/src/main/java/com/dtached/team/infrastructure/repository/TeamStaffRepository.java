package com.dtached.team.infrastructure.repository;

import com.dtached.team.domain.entity.TeamStaff;
import com.dtached.shared.domain.enums.TeamStaffRole;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import com.dtached.auth.domain.entity.User;

@Repository
public interface TeamStaffRepository extends JpaRepository<TeamStaff, Long> {
    List<TeamStaff> findByTeamId(Long teamId);
    List<TeamStaff> findByUserId(Long userId);
    Optional<TeamStaff> findByUserIdAndTeamId(Long userId, Long teamId);
    List<TeamStaff> findByRole(TeamStaffRole role);

    /**
     * Find all staff rows for a team with a given role, eagerly loading the
     * associated User so the caller can access {@code staff.getUser().getId()}
     * without an open Hibernate session (e.g. inside an {@code @Async} listener).
     *
     * <p>Returns a {@code List} rather than {@code Optional} because the schema
     * only enforces uniqueness on {@code (user_id, team_id)}, not on
     * {@code (team_id, role)}. Two concurrent inserts can produce duplicate
     * HEAD_COACH rows; returning a List lets callers pick the first one and
     * warn rather than throwing {@code IncorrectResultSizeDataAccessException}.
     */
    @Query("SELECT s FROM TeamStaff s JOIN FETCH s.user WHERE s.team.id = :teamId AND s.role = :role")
    List<TeamStaff> findByTeamIdAndRoleWithUser(@Param("teamId") Long teamId,
                                                @Param("role") TeamStaffRole role);

    /**
     * All team-staff rows with their user + team eager-fetched in one query —
     * backs the admin coach contact-sheet export (no per-row lazy loads). Both
     * associations are single-valued, so no DISTINCT is needed.
     */
    @Query("SELECT s FROM TeamStaff s JOIN FETCH s.user JOIN FETCH s.team")
    List<TeamStaff> findAllWithUserAndTeam();
}
