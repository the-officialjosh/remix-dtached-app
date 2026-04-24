package com.dtached.event.infrastructure.repository;

import com.dtached.event.domain.entity.TournamentEvent;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.test.context.TestPropertySource;

import java.time.LocalDate;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Slice test for {@code EventRepository.findBySlug(String)} — the lookup that
 * backs {@code GET /api/public/events/{slug}} (Wave-2 D.1, issue #742).
 *
 * <p>Flyway is disabled so Hibernate can build the schema on H2; the
 * production Postgres-only migrations are not portable.
 */
@DataJpaTest
@TestPropertySource(properties = {
        "spring.flyway.enabled=false",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
class PublicEventRepositoryTest {

    @Autowired private TestEntityManager em;
    @Autowired private EventRepository repository;

    @Test
    void findBySlug_returnsEventForMatchingSlug() {
        TournamentEvent event = em.persist(TournamentEvent.builder()
                .name("Spring Cup")
                .slug("spring-cup-1")
                .startDate(LocalDate.now().plusDays(7))
                .endDate(LocalDate.now().plusDays(8))
                .build());
        em.flush();
        em.clear();

        Optional<TournamentEvent> found = repository.findBySlug("spring-cup-1");

        assertThat(found).isPresent();
        assertThat(found.get().getId()).isEqualTo(event.getId());
    }

    @Test
    void findBySlug_returnsEmptyForUnknownSlug() {
        assertThat(repository.findBySlug("does-not-exist")).isEmpty();
    }
}
