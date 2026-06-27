package com.dtached.event.infrastructure.repository;

import com.dtached.event.domain.entity.EventScheduleItem;
import com.dtached.event.domain.entity.TournamentEvent;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.test.context.TestPropertySource;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Slice test for {@link EventScheduleItemRepository} (#968). Verifies the agenda
 * ordering (startTime, then sortOrder tie-break) and event-scoped delete.
 *
 * <p>Flyway is disabled so Hibernate builds the schema from entities on H2 —
 * V129 is PostgreSQL syntax.
 */
@DataJpaTest
@TestPropertySource(properties = {
        "spring.flyway.enabled=false",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
class EventScheduleItemRepositoryTest {

    @Autowired private TestEntityManager em;
    @Autowired private EventScheduleItemRepository repository;

    private TournamentEvent persistEvent() {
        return em.persistAndFlush(TournamentEvent.builder()
                .name("D7on7")
                .startDate(LocalDate.of(2026, 6, 27))
                .endDate(LocalDate.of(2026, 6, 27))
                .build());
    }

    private EventScheduleItem item(TournamentEvent e, String label, LocalDateTime start, int sort) {
        return EventScheduleItem.builder()
                .event(e).label(label).startTime(start).sortOrder(sort).build();
    }

    @Test
    void findByEventId_ordersByStartTimeThenSortOrder() {
        TournamentEvent e = persistEvent();
        // Inserted out of order; the two 13:00 items must fall back to sortOrder.
        em.persist(item(e, "Competitions", LocalDateTime.of(2026, 6, 27, 14, 30), 0));
        em.persist(item(e, "Media Day",    LocalDateTime.of(2026, 6, 27, 13, 0), 1));
        em.persist(item(e, "Registration", LocalDateTime.of(2026, 6, 27, 13, 0), 0));
        em.flush();
        em.clear();

        List<EventScheduleItem> ordered =
                repository.findByEventIdOrderByStartTimeAscSortOrderAsc(e.getId());

        assertThat(ordered).extracting(EventScheduleItem::getLabel)
                .containsExactly("Registration", "Media Day", "Competitions");
    }

    @Test
    void deleteByEventId_removesOnlyThatEventsItems() {
        TournamentEvent a = persistEvent();
        TournamentEvent b = persistEvent();
        em.persist(item(a, "A1", LocalDateTime.of(2026, 6, 27, 13, 0), 0));
        em.persist(item(b, "B1", LocalDateTime.of(2026, 6, 27, 13, 0), 0));
        em.flush();

        repository.deleteByEventId(a.getId());
        em.flush();
        em.clear();

        assertThat(repository.findByEventIdOrderByStartTimeAscSortOrderAsc(a.getId())).isEmpty();
        assertThat(repository.findByEventIdOrderByStartTimeAscSortOrderAsc(b.getId())).hasSize(1);
    }
}
