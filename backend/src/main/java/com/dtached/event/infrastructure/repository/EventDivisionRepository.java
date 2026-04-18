package com.dtached.event.infrastructure.repository;

import com.dtached.event.domain.entity.EventDivision;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface EventDivisionRepository extends JpaRepository<EventDivision, Long> {
    List<EventDivision> findByEventId(Long eventId);
}
