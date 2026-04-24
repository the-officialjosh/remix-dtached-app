package com.dtached.checkin.infrastructure.repository;

import com.dtached.checkin.domain.entity.CheckInStatus;
import com.dtached.checkin.domain.entity.EventCheckIn;
import jakarta.persistence.PersistenceException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.context.TestPropertySource;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Slice test for the {@link EventCheckInRepository} derived queries and
 * the {@code @SQLRestriction} soft-delete filter (issue #855 H.7).
 *
 * <p>Flyway is disabled so Hibernate can build the schema from entities
 * against H2 — the production V98 migration uses PostgreSQL-only syntax.
 * Pattern-matches {@code EventRegistrationRepositoryTest}.
 */
@DataJpaTest
@TestPropertySource(properties = {
        "spring.flyway.enabled=false",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
class EventCheckInRepositoryTest {

    @Autowired private TestEntityManager em;
    @Autowired private EventCheckInRepository repository;

    private EventCheckIn row(long eventId, long playerId, CheckInStatus status) {
        return EventCheckIn.builder()
                .eventId(eventId)
                .playerId(playerId)
                .teamId(100L)
                .divisionId(200L)
                .status(status)
                .build();
    }

    @Test
    void countByEventIdAndStatus_returnsOnePerStatus() {
        em.persist(row(1L, 10L, CheckInStatus.CHECKED_IN));
        em.persist(row(1L, 11L, CheckInStatus.PENDING));
        em.persist(row(1L, 12L, CheckInStatus.FLAGGED));
        em.flush();
        em.clear();

        assertThat(repository.countByEventIdAndStatus(1L, CheckInStatus.CHECKED_IN)).isEqualTo(1L);
        assertThat(repository.countByEventIdAndStatus(1L, CheckInStatus.PENDING)).isEqualTo(1L);
        assertThat(repository.countByEventIdAndStatus(1L, CheckInStatus.FLAGGED)).isEqualTo(1L);
        assertThat(repository.countByEventIdAndStatus(1L, CheckInStatus.DENIED)).isZero();
    }

    @Test
    void duplicateEventPlayerPair_violatesUniqueConstraint() {
        em.persist(row(1L, 10L, CheckInStatus.PENDING));
        em.flush();

        assertThatThrownBy(() -> {
            em.persist(row(1L, 10L, CheckInStatus.CHECKED_IN));
            em.flush();
        }).isInstanceOfAny(DataIntegrityViolationException.class, PersistenceException.class);
    }

    @Test
    void findByEventIdAndStatus_filtersByStatus() {
        em.persist(row(1L, 10L, CheckInStatus.CHECKED_IN));
        em.persist(row(1L, 11L, CheckInStatus.PENDING));
        em.persist(row(1L, 12L, CheckInStatus.PENDING));
        em.flush();
        em.clear();

        Page<EventCheckIn> pending =
                repository.findByEventIdAndStatus(1L, CheckInStatus.PENDING, PageRequest.of(0, 10));
        assertThat(pending.getContent()).hasSize(2);
        assertThat(pending.getContent()).allMatch(r -> r.getStatus() == CheckInStatus.PENDING);
    }

    @Test
    void softDeletedRow_isHiddenByRestriction() {
        EventCheckIn row = em.persist(row(1L, 10L, CheckInStatus.CHECKED_IN));
        em.flush();

        row.setDeletedAt(LocalDateTime.now());
        em.persist(row);
        em.flush();
        em.clear();

        Optional<EventCheckIn> found = repository.findByEventIdAndPlayerId(1L, 10L);
        assertThat(found).isEmpty();
    }
}
