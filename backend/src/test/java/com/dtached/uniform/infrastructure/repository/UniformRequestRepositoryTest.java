package com.dtached.uniform.infrastructure.repository;

import com.dtached.team.domain.entity.Team;
import com.dtached.uniform.domain.entity.UniformRequest;
import com.dtached.uniform.domain.entity.UniformRequestRosterItem;
import com.dtached.uniform.domain.enums.UniformRequestStatus;
import org.hibernate.Hibernate;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.test.context.TestPropertySource;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
@TestPropertySource(properties = {
        "spring.flyway.enabled=false",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
class UniformRequestRepositoryTest {

    @Autowired private TestEntityManager em;
    @Autowired private UniformRequestRepository repository;

    @Test
    void findByIdWithRoster_hydratesRosterCollection() {
        Team team = em.persist(Team.builder().name("Bandits").build());
        UniformRequest req = UniformRequest.builder()
                .team(team)
                .status(UniformRequestStatus.DRAFT)
                .build();
        req.getRoster().add(UniformRequestRosterItem.builder()
                .uniformRequest(req).playerName("Alice").jerseyNumber(7)
                .jerseySize("AM").shortsSize("AM").build());
        req.getRoster().add(UniformRequestRosterItem.builder()
                .uniformRequest(req).playerName("Bob").jerseyNumber(9)
                .jerseySize("AL").shortsSize("AL").build());
        em.persist(req);
        em.flush();
        em.clear();

        UniformRequest found = repository.findByIdWithRoster(req.getId()).orElseThrow();

        assertThat(Hibernate.isInitialized(found.getRoster()))
                .as("roster must be JOIN FETCHed").isTrue();
        assertThat(found.getRoster()).extracting(UniformRequestRosterItem::getPlayerName)
                .containsExactlyInAnyOrder("Alice", "Bob");
    }

    @Test
    void findActiveForTeam_returnsOnlyNonTerminalNonDraftRequests() {
        Team team = em.persist(Team.builder().name("Bandits").build());
        em.persist(UniformRequest.builder().team(team).status(UniformRequestStatus.DELIVERED).build());
        em.persist(UniformRequest.builder().team(team).status(UniformRequestStatus.CANCELLED).build());
        UniformRequest active = em.persist(UniformRequest.builder()
                .team(team).status(UniformRequestStatus.PENDING).build());
        em.flush();
        em.clear();

        assertThat(repository.findActiveForTeam(team.getId()))
                .extracting(UniformRequest::getId)
                .containsExactly(active.getId());
    }

    @Test
    void findCurrentDraftForTeam_returnsTheDraft() {
        Team team = em.persist(Team.builder().name("Bandits").build());
        UniformRequest draft = em.persist(UniformRequest.builder()
                .team(team).status(UniformRequestStatus.DRAFT).build());
        em.persist(UniformRequest.builder().team(team).status(UniformRequestStatus.PENDING).build());
        em.flush();
        em.clear();

        assertThat(repository.findCurrentDraftForTeam(team.getId()))
                .map(UniformRequest::getId)
                .contains(draft.getId());
    }
}
