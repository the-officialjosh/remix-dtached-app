package com.dtached.sponsor.infrastructure.repository;

import com.dtached.event.domain.entity.TournamentEvent;
import com.dtached.sponsor.domain.entity.Sponsor;
import com.dtached.sponsor.domain.entity.SponsorClickEvent;
import com.dtached.sponsor.domain.entity.SponsorPlacement;
import com.dtached.sponsor.domain.enums.SponsorSlot;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.test.context.TestPropertySource;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Slice tests for {@link SponsorClickEventRepository#countByPlacementId} (J.7 / #857).
 * Disables Flyway because the production migrations contain PostgreSQL-only DDL that
 * H2 won't accept; the schema is generated from the entities via {@code create-drop}.
 */
@DataJpaTest
@TestPropertySource(properties = {
        "spring.flyway.enabled=false",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
class SponsorClickEventRepositoryTest {

    @Autowired private TestEntityManager em;
    @Autowired private SponsorClickEventRepository repository;

    private SponsorPlacement persistPlacement(String sponsorName) {
        TournamentEvent event = em.persist(TournamentEvent.builder()
                .name("Spring Cup")
                .startDate(LocalDate.now().plusDays(7))
                .endDate(LocalDate.now().plusDays(8))
                .build());
        Sponsor sponsor = em.persist(Sponsor.builder()
                .name(sponsorName)
                .isActive(true)
                .build());
        return em.persist(SponsorPlacement.builder()
                .event(event)
                .sponsor(sponsor)
                .slot(SponsorSlot.HERO)
                .clickCount(0L)
                .build());
    }

    private void persistClick(SponsorPlacement placement, String url) {
        em.persist(SponsorClickEvent.builder()
                .sponsorPlacementId(placement.getId())
                .normalizedUrl(url)
                .ipHash("a".repeat(64))
                .build());
    }

    @Test
    void countByPlacementId_countsOnlyOwnPlacement() {
        SponsorPlacement target = persistPlacement("Acme");
        SponsorPlacement other = persistPlacement("Other");

        persistClick(target, "https://acme.example");
        persistClick(target, "https://acme.example");
        persistClick(target, "https://acme.example");
        persistClick(other, "https://other.example");

        em.flush();
        em.clear();

        assertThat(repository.countByPlacementId(target.getId())).isEqualTo(3L);
        assertThat(repository.countByPlacementId(other.getId())).isEqualTo(1L);
    }

    @Test
    void countByPlacementId_zeroWhenNoClicks() {
        SponsorPlacement placement = persistPlacement("Acme");
        em.flush();
        em.clear();

        assertThat(repository.countByPlacementId(placement.getId())).isZero();
    }

    @Test
    void save_persistsAllColumns() {
        SponsorPlacement placement = persistPlacement("Acme");
        em.flush();

        SponsorClickEvent saved = repository.save(SponsorClickEvent.builder()
                .sponsorPlacementId(placement.getId())
                .eventId(placement.getEvent().getId())
                .normalizedUrl("https://acme.example/landing")
                .ipHash("a".repeat(64))
                .userAgentHash("b".repeat(64))
                .build());

        em.flush();
        em.clear();

        SponsorClickEvent loaded = repository.findById(saved.getId()).orElseThrow();
        assertThat(loaded.getSponsorPlacementId()).isEqualTo(placement.getId());
        assertThat(loaded.getEventId()).isEqualTo(placement.getEvent().getId());
        assertThat(loaded.getNormalizedUrl()).isEqualTo("https://acme.example/landing");
        assertThat(loaded.getIpHash()).isEqualTo("a".repeat(64));
        assertThat(loaded.getUserAgentHash()).isEqualTo("b".repeat(64));
        assertThat(loaded.getClickedAt()).isNotNull();
    }
}
