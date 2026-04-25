package com.dtached.event.infrastructure.repository;

import com.dtached.event.domain.entity.Game;
import com.dtached.event.domain.entity.TournamentEvent;
import com.dtached.team.domain.entity.Team;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.test.context.TestPropertySource;

import java.time.LocalDate;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Slice test for {@link GameRepository#findByEventIdAndRoundLabelAndGameNumber}
 * — the preemptive uniqueness probe added for A.9 / #731.
 *
 * <p>Flyway is disabled so H2 can stand up the schema from the entity
 * metadata (production migrations use PostgreSQL-only syntax).
 */
@DataJpaTest
@TestPropertySource(properties = {
        "spring.flyway.enabled=false",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
class GameRepositoryRoundNumberTest {

    @Autowired private TestEntityManager em;
    @Autowired private GameRepository repository;

    @Test
    void findsMatchingGameWhenTripleExists() {
        TournamentEvent event = em.persist(TournamentEvent.builder()
                .name("Summer Cup")
                .startDate(LocalDate.now().plusDays(7))
                .endDate(LocalDate.now().plusDays(8))
                .build());
        Team home = em.persist(Team.builder().name("Lions").build());
        Team away = em.persist(Team.builder().name("Eagles").build());

        em.persist(Game.builder()
                .homeTeam(home).awayTeam(away).event(event)
                .roundLabel("Qualifier 1").gameNumber(3).build());
        em.persist(Game.builder()
                .homeTeam(home).awayTeam(away).event(event)
                .roundLabel("Qualifier 1").gameNumber(4).build());
        em.flush();

        Optional<Game> match = repository.findByEventIdAndRoundLabelAndGameNumber(
                event.getId(), "Qualifier 1", 3);
        assertThat(match).isPresent();
        assertThat(match.get().getGameNumber()).isEqualTo(3);
    }

    @Test
    void returnsEmptyWhenTripleAbsent() {
        TournamentEvent event = em.persist(TournamentEvent.builder()
                .name("Fall Cup")
                .startDate(LocalDate.now().plusDays(7))
                .endDate(LocalDate.now().plusDays(8))
                .build());
        Team home = em.persist(Team.builder().name("Lions").build());
        Team away = em.persist(Team.builder().name("Eagles").build());
        em.persist(Game.builder()
                .homeTeam(home).awayTeam(away).event(event)
                .roundLabel("Qualifier 1").gameNumber(3).build());
        em.flush();

        assertThat(repository.findByEventIdAndRoundLabelAndGameNumber(
                event.getId(), "Semifinal A", 3)).isEmpty();
        assertThat(repository.findByEventIdAndRoundLabelAndGameNumber(
                event.getId(), "Qualifier 1", 99)).isEmpty();
    }
}
