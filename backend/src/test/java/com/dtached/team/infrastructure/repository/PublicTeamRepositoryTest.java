package com.dtached.team.infrastructure.repository;

import com.dtached.team.domain.entity.Team;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.test.context.TestPropertySource;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Slice test for {@code TeamRepository.findBySlug(String)} — the lookup that
 * backs {@code GET /api/public/teams/{slug}} (Wave-2 D.2, issue #747).
 *
 * <p>Flyway is disabled so Hibernate can build the schema on H2; the
 * production Postgres-only migrations are not portable.
 */
@DataJpaTest
@TestPropertySource(properties = {
        "spring.flyway.enabled=false",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
class PublicTeamRepositoryTest {

    @Autowired private TestEntityManager em;
    @Autowired private TeamRepository repository;

    @Test
    void findBySlug_returnsTeamForMatchingSlug() {
        Team team = em.persist(Team.builder().name("Bandits").slug("bandits-1").build());
        em.flush();
        em.clear();

        Optional<Team> found = repository.findBySlug("bandits-1");

        assertThat(found).isPresent();
        assertThat(found.get().getId()).isEqualTo(team.getId());
    }

    @Test
    void findBySlug_returnsEmptyForUnknownSlug() {
        assertThat(repository.findBySlug("nope")).isEmpty();
    }
}
