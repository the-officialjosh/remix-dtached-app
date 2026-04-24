package com.dtached.sponsor.infrastructure.repository;

import com.dtached.sponsor.domain.entity.Sponsor;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.test.context.TestPropertySource;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Slice tests for the custom finder on {@link SponsorRepository}. Flyway is
 * disabled because V93 is PostgreSQL-only (BIGSERIAL, partial indexes) and
 * would fail on H2; Hibernate builds the schema from entities instead.
 */
@DataJpaTest
@TestPropertySource(properties = {
        "spring.flyway.enabled=false",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
class SponsorRepositoryTest {

    @Autowired private TestEntityManager em;
    @Autowired private SponsorRepository repository;

    @Test
    void findAllByIsActiveTrueOrderByNameAsc_returnsOnlyActiveSponsorsAlphabetical() {
        em.persist(Sponsor.builder().name("Zeta Corp").isActive(true).build());
        em.persist(Sponsor.builder().name("Alpha Inc").isActive(true).build());
        em.persist(Sponsor.builder().name("Mid Co").isActive(true).build());
        em.persist(Sponsor.builder().name("Hidden LLC").isActive(false).build());

        em.flush();
        em.clear();

        List<Sponsor> active = repository.findAllByIsActiveTrueOrderByNameAsc();

        assertThat(active)
                .extracting(Sponsor::getName)
                .containsExactly("Alpha Inc", "Mid Co", "Zeta Corp");
    }

    @Test
    void findAllByIsActiveTrueOrderByNameAsc_excludesSoftDeleted() {
        em.persist(Sponsor.builder().name("Live One").isActive(true).build());

        Sponsor tombstoned = Sponsor.builder()
                .name("Tombstoned")
                .isActive(true)
                .build();
        tombstoned.setDeletedAt(LocalDateTime.now());
        em.persist(tombstoned);

        em.flush();
        em.clear();

        List<Sponsor> active = repository.findAllByIsActiveTrueOrderByNameAsc();

        assertThat(active)
                .extracting(Sponsor::getName)
                .containsExactly("Live One");
    }
}
