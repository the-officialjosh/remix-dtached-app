package com.dtached.event.infrastructure.repository;

import com.dtached.event.domain.entity.EventPackage;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface EventPackageRepository extends JpaRepository<EventPackage, Long> {
    List<EventPackage> findByEventIdOrderBySortOrderAsc(Long eventId);
    List<EventPackage> findByEventIdAndScopeOrderBySortOrderAsc(Long eventId, String scope);
}
