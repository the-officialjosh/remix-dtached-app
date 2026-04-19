package com.dtached.coach.infrastructure.repository;

import com.dtached.coach.domain.entity.CoachApplication;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface CoachApplicationRepository extends JpaRepository<CoachApplication, Long> {
    Optional<CoachApplication> findByUserIdOrderByCreatedAtDesc(Long userId);
    List<CoachApplication> findByStatusOrderByCreatedAtDesc(String status);
    List<CoachApplication> findAllByOrderByCreatedAtDesc();
    long countByStatus(String status);

    // Public ContactPage submissions share this table with a `[GENERAL CONTACT]` notes prefix —
    // exclude them so the Overview dashboard's "pending coach apps" count matches Teams → Coach Apps.
    @Query("SELECT COUNT(a) FROM CoachApplication a WHERE a.status = :status " +
           "AND (a.notes IS NULL OR a.notes NOT LIKE '[GENERAL CONTACT]%')")
    long countPendingCoachApplications(@Param("status") String status);
}
