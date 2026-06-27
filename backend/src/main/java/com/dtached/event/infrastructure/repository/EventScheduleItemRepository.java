package com.dtached.event.infrastructure.repository;

import com.dtached.event.domain.entity.EventScheduleItem;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface EventScheduleItemRepository extends JpaRepository<EventScheduleItem, Long> {

    /** An event's agenda in display order: chronological, then by tie-break sortOrder. */
    List<EventScheduleItem> findByEventIdOrderByStartTimeAscSortOrderAsc(Long eventId);

    void deleteByEventId(Long eventId);
}
