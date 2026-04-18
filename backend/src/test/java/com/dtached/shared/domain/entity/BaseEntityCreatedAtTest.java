package com.dtached.shared.domain.entity;

import com.dtached.team.domain.entity.Team;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.test.context.TestPropertySource;

import static org.assertj.core.api.Assertions.assertThat;
import com.dtached.team.infrastructure.repository.TeamRepository;

/**
 * Verifies that {@link com.dtached.shared.domain.entity.BaseEntity#createdAt} is automatically
 * populated by {@link org.hibernate.annotations.CreationTimestamp} at insert time
 * (issue #525).
 *
 * <p>Uses {@link Team} as a representative concrete subclass because it was one of the
 * tables that lacked {@code created_at} before this refactor.
 *
 * <p>Flyway is disabled so Hibernate builds the schema from entities against H2.
 */
@DataJpaTest
@TestPropertySource(properties = {
        "spring.flyway.enabled=false",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
class BaseEntityCreatedAtTest {

    @Autowired
    private TestEntityManager em;

    @Autowired
    private TeamRepository teamRepository;

    @Test
    void createdAt_isPopulatedAutomaticallyOnPersist() {
        Team team = em.persist(Team.builder()
                .name("Bandits")
                .build());
        em.flush();
        em.clear();

        Team loaded = teamRepository.findById(team.getId()).orElseThrow();

        assertThat(loaded.getCreatedAt())
                .as("BaseEntity.createdAt must be set by @CreationTimestamp on INSERT")
                .isNotNull();
    }

    @Test
    void createdAt_isNotUpdatedOnSubsequentSave() {
        Team team = em.persist(Team.builder()
                .name("Bandits")
                .build());
        em.flush();
        em.clear();

        // mutate an unrelated field and merge
        Team loaded = teamRepository.findById(team.getId()).orElseThrow();
        var originalCreatedAt = loaded.getCreatedAt();
        loaded.setName("Bandits FC");
        em.merge(loaded);
        em.flush();
        em.clear();

        Team reloaded = teamRepository.findById(team.getId()).orElseThrow();
        assertThat(reloaded.getCreatedAt())
                .as("BaseEntity.createdAt must not change on UPDATE (updatable = false)")
                .isEqualTo(originalCreatedAt);
    }
}
