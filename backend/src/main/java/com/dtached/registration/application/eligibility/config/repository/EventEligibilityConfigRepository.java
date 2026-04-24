package com.dtached.registration.application.eligibility.config.repository;

import com.dtached.registration.application.eligibility.config.EligibilityRuleType;
import com.dtached.registration.application.eligibility.config.EventEligibilityConfig;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface EventEligibilityConfigRepository
        extends JpaRepository<EventEligibilityConfig, Long> {

    Optional<EventEligibilityConfig> findByEventIdAndRuleType(Long eventId, EligibilityRuleType ruleType);

    List<EventEligibilityConfig> findAllByEventId(Long eventId);
}
