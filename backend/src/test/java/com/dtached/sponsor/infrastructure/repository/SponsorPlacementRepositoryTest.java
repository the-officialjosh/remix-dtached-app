package com.dtached.sponsor.infrastructure.repository;

import com.dtached.event.domain.entity.TournamentEvent;
import com.dtached.sponsor.domain.entity.Sponsor;
import com.dtached.sponsor.domain.entity.SponsorPlacement;
import com.dtached.sponsor.domain.enums.SponsorSlot;
import org.hibernate.Hibernate;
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
 * Slice tests for {@link SponsorPlacementRepository#findByEventIdWithSponsor}.
 * Asserts JOIN FETCH hydration via {@link Hibernate#isInitialized} rather than
 * reading the association (the open session would mask a dropped JOIN FETCH
 * by lazily resolving the reference in an extra SELECT).
 */
@DataJpaTest
@TestPropertySource(properties = {
        "spring.flyway.enabled=false",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
class SponsorPlacementRepositoryTest {

    @Autowired private TestEntityManager em;
    @Autowired private SponsorPlacementRepository repository;

    private TournamentEvent persistEvent(String name) {
        return em.persist(TournamentEvent.builder()
                .name(name)
                .startDate(LocalDate.now().plusDays(7))
                .endDate(LocalDate.now().plusDays(8))
                .build());
    }

    private Sponsor persistSponsor(String name) {
        return em.persist(Sponsor.builder().name(name).isActive(true).build());
    }

    @Test
    void findByEventIdWithSponsor_eagerlyLoadsSponsor() {
        TournamentEvent event = persistEvent("Spring Cup");
        Sponsor sponsor = persistSponsor("Acme Co");
        em.persist(SponsorPlacement.builder()
                .event(event)
                .sponsor(sponsor)
                .slot(SponsorSlot.HERO)
                .build());

        em.flush();
        em.clear();

        List<SponsorPlacement> results = repository.findByEventIdWithSponsor(event.getId());

        assertThat(results).hasSize(1);
        assertThat(Hibernate.isInitialized(results.get(0).getSponsor()))
                .as("sponsor must be eager-fetched via JOIN FETCH")
                .isTrue();
    }

    @Test
    void findByEventIdWithSponsor_filtersByEvent() {
        TournamentEvent event1 = persistEvent("Spring Cup");
        TournamentEvent event2 = persistEvent("Fall Classic");
        Sponsor sponsor = persistSponsor("Acme Co");

        em.persist(SponsorPlacement.builder()
                .event(event1)
                .sponsor(sponsor)
                .slot(SponsorSlot.HERO)
                .build());
        em.persist(SponsorPlacement.builder()
                .event(event2)
                .sponsor(sponsor)
                .slot(SponsorSlot.FOOTER)
                .build());

        em.flush();
        em.clear();

        List<SponsorPlacement> forEvent1 = repository.findByEventIdWithSponsor(event1.getId());

        assertThat(forEvent1).hasSize(1);
        assertThat(forEvent1.get(0).getSlot()).isEqualTo(SponsorSlot.HERO);
    }

    @Test
    void findByEventIdWithSponsor_excludesSoftDeleted() {
        TournamentEvent event = persistEvent("Spring Cup");
        Sponsor sponsor = persistSponsor("Acme Co");

        em.persist(SponsorPlacement.builder()
                .event(event)
                .sponsor(sponsor)
                .slot(SponsorSlot.HERO)
                .build());

        SponsorPlacement tombstoned = SponsorPlacement.builder()
                .event(event)
                .sponsor(sponsor)
                .slot(SponsorSlot.FOOTER)
                .build();
        tombstoned.setDeletedAt(LocalDateTime.now());
        em.persist(tombstoned);

        em.flush();
        em.clear();

        List<SponsorPlacement> results = repository.findByEventIdWithSponsor(event.getId());

        assertThat(results).hasSize(1);
        assertThat(results.get(0).getSlot()).isEqualTo(SponsorSlot.HERO);
    }
}
