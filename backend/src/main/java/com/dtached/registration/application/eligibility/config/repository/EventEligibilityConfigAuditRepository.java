package com.dtached.registration.application.eligibility.config.repository;

import com.dtached.registration.application.eligibility.config.EventEligibilityConfigAudit;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface EventEligibilityConfigAuditRepository
        extends JpaRepository<EventEligibilityConfigAudit, Long> {

    Page<EventEligibilityConfigAudit> findByEventIdOrderByChangedAtDesc(Long eventId, Pageable pageable);
}
