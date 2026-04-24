package com.dtached.team.infrastructure.repository;

import com.dtached.team.domain.entity.TeamOnboardingRequest;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;
import java.util.List;

public interface TeamOnboardingRequestRepository extends JpaRepository<TeamOnboardingRequest, Long> {
    List<TeamOnboardingRequest> findAllByOrderByCreatedAtDesc();
    List<TeamOnboardingRequest> findByStatus(String status);
    List<TeamOnboardingRequest> findByCreatedAtAfter(LocalDateTime since);
    long countByStatus(String status);
}
