package com.dtached.registration.infrastructure.repository;

import com.dtached.registration.domain.entity.EventRegistration;
import com.dtached.team.domain.entity.Team;
import com.dtached.event.domain.entity.TournamentEvent;
import jakarta.persistence.EntityManager;
import jakarta.persistence.OptimisticLockException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.test.context.TestPropertySource;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * Verifies that the {@code @Version} optimistic-lock column on
 * {@link EventRegistration} prevents silent last-write-wins overwrites
 * (fixes issue #230 — concurrent updateTeamRegistration race condition).
 *
 * <p>Flyway disabled: production migrations use PostgreSQL-only syntax; H2
 * builds the schema from entities via {@code create-drop} instead.
 */
@DataJpaTest
@TestPropertySource(properties = {
        "spring.flyway.enabled=false",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
class EventRegistrationOptimisticLockTest {

    @Autowired private TestEntityManager em;
    @Autowired private EventRegistrationRepository repository;

    @Test
    void version_startsAtZero_afterInitialPersist() {
        EventRegistration reg = em.persist(buildReg());
        em.flush();

        assertThat(reg.getVersion())
                .as("version must be initialised to 0 on first persist")
                .isEqualTo(0L);
    }

    @Test
    void version_incrementsOnEachSave() {
        EventRegistration reg = em.persist(buildReg());
        em.flush();
        em.clear();

        EventRegistration loaded = repository.findById(reg.getId()).orElseThrow();
        loaded.setNotes("first update");
        repository.save(loaded);
        em.flush();
        em.clear();

        EventRegistration reloaded = repository.findById(reg.getId()).orElseThrow();
        assertThat(reloaded.getVersion())
                .as("version must increment to 1 after one update")
                .isEqualTo(1L);
    }

    @Test
    void concurrentUpdate_throwsOptimisticLockException() {
        // Issue #230: two callers both read version=0, both try to save — the second
        // must fail with OptimisticLockException instead of silently overwriting.
        EventRegistration reg = em.persist(buildReg());
        em.flush();
        em.clear();

        // Simulate "first writer" — load, mutate, save.  Version becomes 1.
        EntityManager rawEm = em.getEntityManager();
        EventRegistration firstWriter = rawEm.find(EventRegistration.class, reg.getId());
        firstWriter.setNotes("first writer wins");
        rawEm.merge(firstWriter);
        rawEm.flush();
        rawEm.clear();

        // Simulate "stale second writer" — still holding version=0 snapshot.
        EventRegistration staleWriter = EventRegistration.builder()
                .id(reg.getId())
                .event(firstWriter.getEvent())
                .team(firstWriter.getTeam())
                .notes("second writer (stale)")
                .build();
        // Force version back to the original 0 to simulate the stale read.
        staleWriter.setVersion(0L);

        // We assert jakarta.persistence.OptimisticLockException (not Spring's
        // ObjectOptimisticLockingFailureException) because this test drives the raw
        // EntityManager directly — Spring's exception-translation layer only wraps
        // JPA exceptions when the call goes through a Spring-managed repository proxy.
        assertThrows(OptimisticLockException.class, () -> {
            rawEm.merge(staleWriter);
            rawEm.flush();
        }, "Concurrent update with stale version must raise OptimisticLockException");
    }

    // ─── helpers ───

    private EventRegistration buildReg() {
        TournamentEvent event = em.persist(TournamentEvent.builder()
                .name("Optimistic Lock Cup")
                .startDate(LocalDate.now().plusDays(7))
                .endDate(LocalDate.now().plusDays(8))
                .build());
        Team team = em.persist(Team.builder().name("Phantoms").build());
        return EventRegistration.builder()
                .event(event)
                .team(team)
                .build();
    }
}
