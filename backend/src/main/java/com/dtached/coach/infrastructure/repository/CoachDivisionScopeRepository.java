package com.dtached.coach.infrastructure.repository;

import com.dtached.coach.domain.entity.CoachDivisionScope;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface CoachDivisionScopeRepository extends JpaRepository<CoachDivisionScope, Long> {
    List<CoachDivisionScope> findByTeamStaffId(Long teamStaffId);
    List<CoachDivisionScope> findByDivisionId(Long divisionId);
    boolean existsByTeamStaffIdAndDivisionId(Long teamStaffId, Long divisionId);
    void deleteByTeamStaffId(Long teamStaffId);
    void deleteByTeamStaffIdAndDivisionId(Long teamStaffId, Long divisionId);
    void deleteByDivisionId(Long divisionId);
}
