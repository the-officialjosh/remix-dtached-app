package com.dtached.repository;

import com.dtached.model.TeamStaff;
import com.dtached.model.enums.TeamStaffRole;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface TeamStaffRepository extends JpaRepository<TeamStaff, Long> {
    List<TeamStaff> findByTeamId(Long teamId);
    List<TeamStaff> findByUserId(Long userId);
    Optional<TeamStaff> findByUserIdAndTeamId(Long userId, Long teamId);
    List<TeamStaff> findByRole(TeamStaffRole role);

    /**
     * Find the head coach for a team, eagerly loading the associated User so
     * the caller can access {@code staff.getUser().getId()} without an open
     * Hibernate session (e.g. inside an {@code @Async} listener).
     */
    @Query("SELECT s FROM TeamStaff s JOIN FETCH s.user WHERE s.team.id = :teamId AND s.role = :role")
    Optional<TeamStaff> findByTeamIdAndRoleWithUser(@Param("teamId") Long teamId,
                                                     @Param("role") TeamStaffRole role);
}
