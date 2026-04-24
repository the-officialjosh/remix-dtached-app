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

    private Sponsor persistSponsor(String name, boolean active) {
        return em.persist(Sponsor.builder().name(name).isActive(active).build());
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

    // ─── findActiveByEventIdWithSponsor (J.6) ───

    @Test
    void findActiveByEventIdWithSponsor_includesNowInRange() {
        TournamentEvent event = persistEvent("Spring Cup");
        Sponsor sponsor = persistSponsor("Acme Co");
        LocalDateTime now = LocalDateTime.now();
        em.persist(SponsorPlacement.builder()
                .event(event)
                .sponsor(sponsor)
                .slot(SponsorSlot.HERO)
                .activeFrom(now.minusDays(1))
                .activeTo(now.plusDays(1))
                .build());

        em.flush();
        em.clear();

        List<SponsorPlacement> results =
                repository.findActiveByEventIdWithSponsor(event.getId(), now);

        assertThat(results).hasSize(1);
        assertThat(Hibernate.isInitialized(results.get(0).getSponsor()))
                .as("sponsor must be eager-fetched via JOIN FETCH")
                .isTrue();
    }

    @Test
    void findActiveByEventIdWithSponsor_excludesScheduledFuturePlacement() {
        TournamentEvent event = persistEvent("Spring Cup");
        Sponsor sponsor = persistSponsor("Acme Co");
        LocalDateTime now = LocalDateTime.now();
        em.persist(SponsorPlacement.builder()
                .event(event)
                .sponsor(sponsor)
                .slot(SponsorSlot.HERO)
                .activeFrom(now.plusDays(1))
                .activeTo(now.plusDays(5))
                .build());

        em.flush();
        em.clear();

        List<SponsorPlacement> results =
                repository.findActiveByEventIdWithSponsor(event.getId(), now);

        assertThat(results).isEmpty();
    }

    @Test
    void findActiveByEventIdWithSponsor_excludesExpiredPlacement() {
        TournamentEvent event = persistEvent("Spring Cup");
        Sponsor sponsor = persistSponsor("Acme Co");
        LocalDateTime now = LocalDateTime.now();
        em.persist(SponsorPlacement.builder()
                .event(event)
                .sponsor(sponsor)
                .slot(SponsorSlot.HERO)
                .activeFrom(now.minusDays(5))
                .activeTo(now.minusDays(1))
                .build());

        em.flush();
        em.clear();

        List<SponsorPlacement> results =
                repository.findActiveByEventIdWithSponsor(event.getId(), now);

        assertThat(results).isEmpty();
    }

    @Test
    void findActiveByEventIdWithSponsor_includesNullBounds() {
        TournamentEvent event = persistEvent("Spring Cup");
        Sponsor sponsor = persistSponsor("Acme Co");
        em.persist(SponsorPlacement.builder()
                .event(event)
                .sponsor(sponsor)
                .slot(SponsorSlot.HERO)
                .activeFrom(null)
                .activeTo(null)
                .build());

        em.flush();
        em.clear();

        List<SponsorPlacement> results = repository.findActiveByEventIdWithSponsor(
                event.getId(), LocalDateTime.now());

        assertThat(results).hasSize(1);
    }

    @Test
    void findActiveByEventIdWithSponsor_includesOneSidedBound() {
        TournamentEvent event = persistEvent("Spring Cup");
        Sponsor sponsor = persistSponsor("Acme Co");
        LocalDateTime now = LocalDateTime.now();
        em.persist(SponsorPlacement.builder()
                .event(event)
                .sponsor(sponsor)
                .slot(SponsorSlot.HERO)
                .activeFrom(null)
                .activeTo(now.plusDays(1))
                .build());

        em.flush();
        em.clear();

        List<SponsorPlacement> results =
                repository.findActiveByEventIdWithSponsor(event.getId(), now);

        assertThat(results).hasSize(1);
    }

    @Test
    void findActiveByEventIdWithSponsor_excludesInactiveSponsor() {
        TournamentEvent event = persistEvent("Spring Cup");
        Sponsor disabled = persistSponsor("Disabled Co", false);
        LocalDateTime now = LocalDateTime.now();
        em.persist(SponsorPlacement.builder()
                .event(event)
                .sponsor(disabled)
                .slot(SponsorSlot.HERO)
                .activeFrom(now.minusDays(1))
                .activeTo(now.plusDays(1))
                .build());

        em.flush();
        em.clear();

        List<SponsorPlacement> results =
                repository.findActiveByEventIdWithSponsor(event.getId(), now);

        assertThat(results).isEmpty();
    }

    // ─── incrementClickCount (J.7) ───

    @Test
    void incrementClickCount_incrementsCounterAtomically() {
        TournamentEvent event = persistEvent("Spring Cup");
        Sponsor sponsor = persistSponsor("Acme Co");
        SponsorPlacement placement = em.persist(SponsorPlacement.builder()
                .event(event)
                .sponsor(sponsor)
                .slot(SponsorSlot.HERO)
                .clickCount(0L)
                .build());

        em.flush();
        em.clear();

        int firstUpdated = repository.incrementClickCount(placement.getId());
        em.flush();
        em.clear();

        assertThat(firstUpdated).isEqualTo(1);
        SponsorPlacement afterFirst = repository.findById(placement.getId()).orElseThrow();
        assertThat(afterFirst.getClickCount()).isEqualTo(1L);

        int secondUpdated = repository.incrementClickCount(placement.getId());
        em.flush();
        em.clear();

        assertThat(secondUpdated).isEqualTo(1);
        SponsorPlacement afterSecond = repository.findById(placement.getId()).orElseThrow();
        assertThat(afterSecond.getClickCount()).isEqualTo(2L);
    }
}
