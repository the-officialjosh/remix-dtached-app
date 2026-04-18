package com.dtached.coach.infrastructure.repository;

import com.dtached.coach.domain.entity.CoachApplication;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface CoachApplicationRepository extends JpaRepository<CoachApplication, Long> {
    Optional<CoachApplication> findByUserIdOrderByCreatedAtDesc(Long userId);
    List<CoachApplication> findByStatusOrderByCreatedAtDesc(String status);
    List<CoachApplication> findAllByOrderByCreatedAtDesc();
    long countByStatus(String status);
}
